/*
 * Satin
 * Copyright (C) 2019-2026 Ladysnake
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; If not, see <https://www.gnu.org/licenses>.
 */
package org.ladysnake.satin.impl;

import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.resources.Identifier;
import org.apiguardian.api.API;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satin.Satin;
import org.ladysnake.satin.api.managed.uniform.SamplerUniform;
import org.ladysnake.satin.api.managed.uniform.Uniform1f;
import org.ladysnake.satin.api.managed.uniform.Uniform1i;
import org.ladysnake.satin.api.managed.uniform.Uniform2f;
import org.ladysnake.satin.api.managed.uniform.Uniform2i;
import org.ladysnake.satin.api.managed.uniform.Uniform3f;
import org.ladysnake.satin.api.managed.uniform.Uniform3i;
import org.ladysnake.satin.api.managed.uniform.Uniform4f;
import org.ladysnake.satin.api.managed.uniform.Uniform4i;
import org.ladysnake.satin.api.managed.uniform.UniformFinder;
import org.ladysnake.satin.api.managed.uniform.UniformMat4;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.apiguardian.api.API.Status.INTERNAL;

/**
 * A shader that can be torn down and rebuilt any number of times - on resource reload, or when the
 * window changes size - while the {@code Uniform*} handles callers hold on to stay valid across the
 * churn.
 *
 * @param <S> the Minecraft-side shader object being managed
 */
public abstract class ResettableManagedShaderBase<S extends AutoCloseable> implements UniformFinder, SatinShader {
    private final Identifier location;
    private final Map<String, ManagedUniform> managedUniforms = new HashMap<>();
    private final Map<String, ManagedSamplerUniform> managedSamplers = new HashMap<>();
    private final List<ManagedUniformBase> allUniforms = new ArrayList<>();

    /** Rebuilt on every load, because the GPU buffers the old blocks wrote into are gone. */
    private List<UniformBlock> uniformBlocks = List.of();

    private boolean errored;

    protected @Nullable S shader;

    protected ResettableManagedShaderBase(Identifier location) {
        this.location = location;
    }

    @API(status = INTERNAL)
    public void initializeOrLog(ResourceProvider resources) {
        try {
            this.initialize(resources);
        } catch (IOException | RuntimeException e) {
            this.errored = true;
            this.logInitError(e);
        }
    }

    protected abstract void logInitError(Exception e);

    protected void initialize(ResourceProvider resources) throws IOException {
        this.release();
        Minecraft mc = Minecraft.getInstance();
        this.shader = this.parseShader(resources, mc, this.location);
        this.uniformBlocks = this.buildUniformBlocks(resources);
        this.setup(mc.getWindow().getWidth(), mc.getWindow().getHeight());
    }

    protected abstract S parseShader(ResourceProvider resources, Minecraft mc, Identifier location) throws IOException;

    /**
     * Collects the std140 blocks of the shader that was just parsed. Runs once per load, before any
     * uniform is rebound.
     */
    protected abstract List<UniformBlock> buildUniformBlocks(ResourceProvider resources) throws IOException;

    @Override
    public List<UniformBlock> getUniformBlocks() {
        return this.uniformBlocks;
    }

    public void release() {
        if (this.shader != null) {
            for (ManagedUniformBase uniform : this.allUniforms) {
                uniform.clearUniformTargets();
            }
            this.uniformBlocks = List.of();

            try {
                this.shader.close();
            } catch (Exception e) {
                throw new RuntimeException("Failed to release shader " + this.location, e);
            } finally {
                this.shader = null;
            }
        }
        this.errored = false;
    }

    /**
     * Points every uniform the caller has asked for at the shader that was just loaded, warning about
     * any the shader does not declare.
     */
    protected void bindManagedUniforms() {
        for (ManagedUniformBase uniform : this.allUniforms) {
            if (!uniform.findUniformTargets(this)) {
                Satin.LOGGER.warn("No uniform or sampler found with name {} in shader {}", uniform.getName(), this.location);
            }
        }
    }

    /**
     * Flushes every block whose value changed since the last upload. Must run outside a render pass.
     */
    protected void uploadUniforms() {
        for (UniformBlock block : this.uniformBlocks) {
            block.upload();
        }
    }

    protected Collection<ManagedUniformBase> getManagedUniforms() {
        return this.allUniforms;
    }

    public boolean isInitialized() {
        return this.shader != null;
    }

    public boolean isErrored() {
        return this.errored;
    }

    public Identifier getLocation() {
        return this.location;
    }

    private ManagedUniform manageUniform(String uniformName, int count) {
        ManagedUniform existing = this.managedUniforms.get(uniformName);
        if (existing != null) {
            return existing;
        }

        ManagedUniform uniform = new ManagedUniform(uniformName, count);
        this.managedUniforms.put(uniformName, uniform);
        this.register(uniform, uniformName, "uniform");
        return uniform;
    }

    protected ManagedSamplerUniform manageSampler(String samplerName) {
        ManagedSamplerUniform existing = this.managedSamplers.get(samplerName);
        if (existing != null) {
            return existing;
        }

        ManagedSamplerUniform sampler = new ManagedSamplerUniform(samplerName);
        this.managedSamplers.put(samplerName, sampler);
        this.register(sampler, samplerName, "sampler");
        return sampler;
    }

    private void register(ManagedUniformBase uniform, String name, String kind) {
        this.allUniforms.add(uniform);
        // Mods usually ask for their uniforms in field initializers, long before any shader has
        // loaded; those get bound by bindManagedUniforms(). Only a late request has to bind here.
        if (this.shader != null && !uniform.findUniformTargets(this)) {
            Satin.LOGGER.warn("No {} found with name {} in shader {}", kind, name, this.location);
        }
    }

    @Override
    public Uniform1i findUniform1i(String uniformName) {
        return this.manageUniform(uniformName, 1);
    }

    @Override
    public Uniform2i findUniform2i(String uniformName) {
        return this.manageUniform(uniformName, 2);
    }

    @Override
    public Uniform3i findUniform3i(String uniformName) {
        return this.manageUniform(uniformName, 3);
    }

    @Override
    public Uniform4i findUniform4i(String uniformName) {
        return this.manageUniform(uniformName, 4);
    }

    @Override
    public Uniform1f findUniform1f(String uniformName) {
        return this.manageUniform(uniformName, 1);
    }

    @Override
    public Uniform2f findUniform2f(String uniformName) {
        return this.manageUniform(uniformName, 2);
    }

    @Override
    public Uniform3f findUniform3f(String uniformName) {
        return this.manageUniform(uniformName, 3);
    }

    @Override
    public Uniform4f findUniform4f(String uniformName) {
        return this.manageUniform(uniformName, 4);
    }

    @Override
    public UniformMat4 findUniformMat4(String uniformName) {
        return this.manageUniform(uniformName, 16);
    }

    @Override
    public SamplerUniform findSampler(String samplerName) {
        return this.manageSampler(samplerName);
    }

    @API(status = INTERNAL)
    public abstract void setup(int newWidth, int newHeight);

    @Override
    public String toString() {
        return "%s[%s]".formatted(this.getClass().getSimpleName(), this.location);
    }
}
