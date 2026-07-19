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

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satin.Satin;
import org.ladysnake.satin.api.managed.ManagedCoreShader;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ResettableManagedCoreShader extends ResettableManagedShaderBase<CoreShaderProgram> implements ManagedCoreShader {
    private final Consumer<ManagedCoreShader> initCallback;
    private final RenderLayerSupplier renderLayerSupplier;
    private final VertexFormat vertexFormat;
    private final PrimitiveTopology drawMode;

    public ResettableManagedCoreShader(Identifier location, VertexFormat vertexFormat, PrimitiveTopology drawMode, Consumer<ManagedCoreShader> initCallback) {
        super(location);
        this.vertexFormat = vertexFormat;
        this.drawMode = drawMode;
        this.initCallback = initCallback;
        this.renderLayerSupplier = RenderLayerSupplier.pipeline(
                "%s_%d".formatted(location, System.identityHashCode(this)),
                this::getRenderPipeline
        );
    }

    @Override
    protected CoreShaderProgram parseShader(ResourceProvider resources, Minecraft mc, Identifier location) throws IOException {
        return CoreShaderLoader.load(resources, location, this.vertexFormat, this.drawMode);
    }

    @Override
    protected List<UniformBlock> buildUniformBlocks(ResourceProvider resources) {
        return this.shader == null ? List.of() : this.shader.getBlocks();
    }

    @Override
    public void setup(int newWidth, int newHeight) {
        this.bindManagedUniforms();
        // Layers cached against the previous load still point at a pipeline that has been thrown away.
        this.renderLayerSupplier.invalidate();
        this.initCallback.accept(this);
    }

    @Override
    public @Nullable RenderPipeline getRenderPipeline() {
        CoreShaderProgram program = this.getProgramOrLog();
        return program == null ? null : program.getPipeline();
    }

    @Override
    public RenderType getRenderLayer(RenderType baseLayer) {
        // Force a load: the layer we return captures the pipeline, so it has to exist by now.
        this.getProgramOrLog();
        return this.renderLayerSupplier.getRenderLayer(baseLayer);
    }

    @Override
    public boolean bindSampler(String samplerName, Supplier<GpuTextureView> texture) {
        // A core shader's textures come from the render layer it is used with, and a render layer
        // resolves them from a texture manager id. There is nowhere to plug an arbitrary texture in.
        Satin.LOGGER.warn(
                "Cannot bind sampler {} on core shader {}: core shader samplers are bound by the render layer, not by Satin",
                samplerName, this.getLocation());
        return false;
    }

    @Override
    protected void logInitError(Exception e) {
        Satin.LOGGER.error("Could not create core shader {}", this.getLocation(), e);
    }

    private @Nullable CoreShaderProgram getProgramOrLog() {
        if (!this.isInitialized() && !this.isErrored()) {
            this.initializeOrLog(Minecraft.getInstance().getResourceManager());
        }
        return this.shader;
    }
}
