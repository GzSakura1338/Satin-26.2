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
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.UniformValue;

import java.util.List;
import java.util.Map;

/**
 * The parts of a {@link PostEffectPass} Satin needs but Minecraft keeps to itself.
 *
 * @see org.ladysnake.satin.mixin.client.gl.PostEffectPassMixin
 */
public interface SatinPostEffectPass {
    /** The GPU-side std140 blocks this pass binds when it draws, keyed by block name. */
    Map<String, GpuBuffer> satin$getUniformBuffers();

    /** This pass's sampler inputs. Mutable: Satin swaps entries out to redirect a sampler at another texture. */
    List<PostPass.Input> satin$getSamplers();

    /** The compiled pipeline, whose declared sampler names bound what this pass can bind. */
    RenderPipeline satin$getPipeline();

    /**
     * The uniform values as declared in json, keyed by block name and ordered as they are laid out in
     * std140. Minecraft writes these into the GPU buffers and then discards them; Satin keeps them so
     * it can rebuild a block around whichever members the caller has overridden.
     */
    Map<String, List<UniformValue>> satin$getUniformDeclarations();
}
