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

import com.mojang.blaze3d.textures.GpuTextureView;

import java.util.List;
import java.util.function.Supplier;

/**
 * What a managed uniform needs from the shader it is attached to.
 *
 * <p>Post effects and core shaders reach the GPU by very different routes - one is a chain of passes
 * driven by Minecraft, the other a render pipeline Satin drives itself - but a uniform only cares
 * about the uniform blocks it can write into and the samplers it can rebind. This is that common
 * ground.
 */
public interface SatinShader {
    /**
     * Every std140 block this shader declares. A post effect contributes one list per pass, so the
     * same uniform name may legitimately appear in several blocks and get written to all of them.
     */
    List<UniformBlock> getUniformBlocks();

    /**
     * Points a declared sampler at a different texture.
     *
     * <p>The sampler has to already exist in the shader's json definition: a render pipeline's
     * sampler list is fixed when it is compiled, so a sampler that was never declared has nowhere
     * to bind to.
     *
     * @param samplerName the sampler's name, as declared in json
     * @param texture     resolved anew on every frame, so it survives the underlying texture being reallocated
     * @return {@code false} if the shader declares no such sampler
     */
    boolean bindSampler(String samplerName, Supplier<GpuTextureView> texture);
}
