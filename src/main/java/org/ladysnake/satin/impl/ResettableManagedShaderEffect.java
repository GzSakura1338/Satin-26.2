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

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.resources.Identifier;
import org.apiguardian.api.API;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.ladysnake.satin.Satin;
import org.ladysnake.satin.api.managed.ManagedFramebuffer;
import org.ladysnake.satin.api.managed.ManagedShaderEffect;
import org.ladysnake.satin.api.managed.ShaderEffectManager;
import org.ladysnake.satin.api.managed.uniform.SamplerUniformV2;
import org.ladysnake.satin.mixin.client.gl.AccessiblePassesShaderEffect;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.apiguardian.api.API.Status.INTERNAL;

/**
 * A {@link ManagedShaderEffect} that can be {@link #setup} several times in its lifetime,
 * triggering an initialization callback.
 *
 * @see ReloadableShaderEffectManager
 * @see ManagedShaderEffect
 * @since 1.0.0
 */
public final class ResettableManagedShaderEffect extends ResettableManagedShaderBase<PostChain> implements ManagedShaderEffect {

    /** Callback to run once each time the shader effect is initialized. */
    private final Consumer<ManagedShaderEffect> initCallback;
    private final Map<String, FramebufferWrapper> managedTargets = new HashMap<>();

    @API(status = INTERNAL)
    public ResettableManagedShaderEffect(Identifier location, Consumer<ManagedShaderEffect> initCallback) {
        super(location);
        this.initCallback = initCallback;
    }

    @Override
    public @Nullable PostChain getShaderEffect() {
        return this.getShaderOrLog();
    }

    @Override
    public void initialize() throws IOException {
        super.initialize(Minecraft.getInstance().getResourceManager());
    }

    @Override
    protected PostChain parseShader(ResourceProvider resources, Minecraft mc, Identifier location) throws IOException {
        ShaderManager loader = mc.getShaderManager();
        // OUTLINE_TARGETS (main + entity outline) rather than MAIN_TARGETS only: an effect that samples
        // the entity outline buffer is a mainstay of Satin's users, and asking for a target the effect
        // never references costs nothing.
        PostChain processor = loader.getPostChain(location, LevelTargetBundle.OUTLINE_TARGETS);
        if (processor == null) {
            throw new IOException("Failed to load post effect " + location);
        }
        return processor;
    }

    @Override
    protected List<UniformBlock> buildUniformBlocks(ResourceProvider resources) throws IOException {
        PostEffectUniformNames names = PostEffectUniformNames.load(resources, this.getLocation());
        List<PostPass> passes = this.getPasses();
        List<UniformBlock> blocks = new ArrayList<>();

        for (int passIndex = 0; passIndex < passes.size(); passIndex++) {
            SatinPostEffectPass pass = (SatinPostEffectPass) passes.get(passIndex);
            Map<String, GpuBuffer> buffers = pass.satin$getUniformBuffers();

            for (Map.Entry<String, List<UniformValue>> block : pass.satin$getUniformDeclarations().entrySet()) {
                String blockName = block.getKey();
                List<UniformValue> defaults = block.getValue();
                GpuBuffer buffer = buffers.get(blockName);
                if (buffer == null || defaults.isEmpty()) {
                    // Minecraft skips empty blocks entirely, so there is nothing to write into.
                    continue;
                }

                List<String> memberNames = names.getMemberNames(passIndex, blockName);
                if (memberNames.size() != defaults.size()) {
                    Satin.LOGGER.warn(
                            "Uniform block {} of pass {} in {} declares {} members but {} values; uniforms in it will be ignored",
                            blockName, passIndex, this.getLocation(), memberNames.size(), defaults.size());
                    continue;
                }

                blocks.add(new UniformBlock(blockName, memberNames, defaults, buffer));
            }
        }

        return blocks;
    }

    @Override
    public boolean bindSampler(String samplerName, Supplier<GpuTextureView> texture) {
        boolean bound = false;

        for (PostPass pass : this.getPasses()) {
            List<PostPass.Input> samplers = ((SatinPostEffectPass) pass).satin$getSamplers();

            for (int i = 0; i < samplers.size(); i++) {
                PostPass.Input sampler = samplers.get(i);
                if (!sampler.samplerName().equals(samplerName)) {
                    continue;
                }
                // Keep displacing the original, not a SatinSampler we installed on a previous bind,
                // or repeated binds would nest wrappers without bound.
                PostPass.Input fallback = sampler instanceof SatinSampler wrapped ? wrapped.fallback() : sampler;
                samplers.set(i, new SatinSampler(samplerName, sampler.bilinear(), texture, fallback));
                bound = true;
            }
        }

        return bound;
    }

    private List<PostPass> getPasses() {
        PostChain processor = this.shader;
        return processor == null ? List.of() : ((AccessiblePassesShaderEffect) processor).getPasses();
    }

    @Override
    public void setup(int windowWidth, int windowHeight) {
        this.bindManagedUniforms();

        for (FramebufferWrapper target : this.managedTargets.values()) {
            target.onEffectReloaded();
        }

        this.initCallback.accept(this);
    }

    @Override
    public void render(float tickDelta) {
        PostChain processor = this.getShaderEffect();
        if (processor == null) {
            return;
        }

        // Has to happen before the frame graph runs: the GL backend refuses buffer writes while a
        // render pass is open, and every pass of the effect opens one.
        this.uploadUniforms();

        Minecraft mc = Minecraft.getInstance();
        processor.process(mc.gameRenderer.mainRenderTarget(), ((SatinGameRenderer) mc.gameRenderer).satin$getPool());
    }

    @Override
    public ManagedFramebuffer getTarget(String name) {
        // The wrapper resolves the framebuffer on demand: a persistent target is not allocated when
        // the effect loads, but the first time it renders.
        return this.managedTargets.computeIfAbsent(name, n -> new FramebufferWrapper(n, () -> this.shader));
    }

    @Override
    public void setUniformValue(String uniformName, int value) {
        this.findUniform1i(uniformName).set(value);
    }

    @Override
    public void setUniformValue(String uniformName, int value0, int value1) {
        this.findUniform2i(uniformName).set(value0, value1);
    }

    @Override
    public void setUniformValue(String uniformName, int value0, int value1, int value2) {
        this.findUniform3i(uniformName).set(value0, value1, value2);
    }

    @Override
    public void setUniformValue(String uniformName, int value0, int value1, int value2, int value3) {
        this.findUniform4i(uniformName).set(value0, value1, value2, value3);
    }

    @Override
    public void setUniformValue(String uniformName, float value) {
        this.findUniform1f(uniformName).set(value);
    }

    @Override
    public void setUniformValue(String uniformName, float value0, float value1) {
        this.findUniform2f(uniformName).set(value0, value1);
    }

    @Override
    public void setUniformValue(String uniformName, float value0, float value1, float value2) {
        this.findUniform3f(uniformName).set(value0, value1, value2);
    }

    @Override
    public void setUniformValue(String uniformName, float value0, float value1, float value2, float value3) {
        this.findUniform4f(uniformName).set(value0, value1, value2, value3);
    }

    @Override
    public void setUniformValue(String uniformName, Matrix4f value) {
        this.findUniformMat4(uniformName).set(value);
    }

    @Override
    public void setSamplerUniform(String samplerName, AbstractTexture texture) {
        this.findSampler(samplerName).set(texture);
    }

    @Override
    public void setSamplerUniform(String samplerName, RenderTarget textureFbo) {
        this.findSampler(samplerName).set(textureFbo);
    }

    @Override
    public void setSamplerUniform(String samplerName, GpuTextureView textureView) {
        this.findSampler(samplerName).set(textureView);
    }

    @Override
    public SamplerUniformV2 findSampler(String samplerName) {
        return this.manageSampler(samplerName);
    }

    @Override
    protected void logInitError(Exception e) {
        Satin.LOGGER.error("Could not create screen shader {}", this.getLocation(), e);
    }

    private @Nullable PostChain getShaderOrLog() {
        if (!this.isInitialized() && !this.isErrored()) {
            this.initializeOrLog(Minecraft.getInstance().getResourceManager());
        }
        return this.shader;
    }
}
