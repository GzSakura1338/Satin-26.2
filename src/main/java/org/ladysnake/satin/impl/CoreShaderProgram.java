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

import java.util.List;
import java.util.Map;

/**
 * A compiled Satin core shader: a render pipeline, plus the uniform blocks Satin has to bind itself
 * because Minecraft only ever binds the ones it knows about.
 *
 * <p>Registers itself with {@link SatinCoreShaders} on construction so that the render layer draw
 * path can find it again from the pipeline alone, and unregisters on {@link #close()}.
 */
public final class CoreShaderProgram implements AutoCloseable {
    private final RenderPipeline pipeline;
    private final List<UniformBlock> blocks;
    private final Map<String, GpuBuffer> buffers;

    public CoreShaderProgram(RenderPipeline pipeline, List<UniformBlock> blocks, Map<String, GpuBuffer> buffers) {
        this.pipeline = pipeline;
        this.blocks = blocks;
        this.buffers = buffers;
        SatinCoreShaders.register(this);
    }

    public RenderPipeline getPipeline() {
        return this.pipeline;
    }

    public List<UniformBlock> getBlocks() {
        return this.blocks;
    }

    public Map<String, GpuBuffer> getBuffers() {
        return this.buffers;
    }

    @Override
    public void close() {
        SatinCoreShaders.unregister(this);
        for (GpuBuffer buffer : this.buffers.values()) {
            buffer.close();
        }
    }
}
