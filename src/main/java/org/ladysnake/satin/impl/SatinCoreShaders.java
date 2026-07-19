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
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The bridge between a Satin core shader and the draw call that uses it.
 *
 * <p>A render layer draw binds the uniform blocks Minecraft knows about and nothing else, so a
 * pipeline carrying custom uniforms would see stale garbage in them. Satin hooks the draw and fills
 * in the rest, finding the shader by the only thing the draw path has to go on: its pipeline.
 *
 * @see org.ladysnake.satin.mixin.client.render.RenderLayerDrawMixin
 */
public final class SatinCoreShaders {
    private static final Map<RenderPipeline, CoreShaderProgram> PROGRAMS = new ConcurrentHashMap<>();

    private SatinCoreShaders() {
    }

    static void register(CoreShaderProgram program) {
        PROGRAMS.put(program.getPipeline(), program);
    }

    static void unregister(CoreShaderProgram program) {
        PROGRAMS.remove(program.getPipeline());
    }

    private static @Nullable CoreShaderProgram get(RenderPipeline pipeline) {
        // Nearly every draw uses a vanilla pipeline, so this misses far more often than it hits.
        return PROGRAMS.isEmpty() ? null : PROGRAMS.get(pipeline);
    }

    /**
     * Pushes any pending uniform values to the GPU, ahead of a draw with {@code pipeline}.
     *
     * <p>Called before the render pass opens: the backend refuses to write to a buffer while one is.
     */
    public static void uploadUniforms(RenderPipeline pipeline) {
        CoreShaderProgram program = get(pipeline);
        if (program == null) {
            return;
        }
        for (UniformBlock block : program.getBlocks()) {
            block.upload();
        }
    }

    /**
     * Binds Satin's uniform blocks for a draw with {@code pipeline}, on top of the ones Minecraft
     * already bound.
     */
    public static void bindUniforms(RenderPipeline pipeline, RenderPass renderPass) {
        CoreShaderProgram program = get(pipeline);
        if (program == null) {
            return;
        }
        for (Map.Entry<String, GpuBuffer> buffer : program.getBuffers().entrySet()) {
            renderPass.setUniform(buffer.getKey(), buffer.getValue());
        }
    }
}
