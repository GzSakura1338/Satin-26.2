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
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.PostPass;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.function.Supplier;

/**
 * A post effect sampler whose texture is whatever Satin's caller last pointed it at.
 *
 * <p>Stands in for the {@code TargetSampler} or {@code TextureSampler} the json declared, so the
 * sampler keeps its name (and therefore its binding in the compiled pipeline) while reading from a
 * texture Minecraft knows nothing about - a frozen depth map, say.
 *
 * @param fallback the sampler Satin displaced, used whenever the caller has not supplied a texture
 */
public record SatinSampler(
        String samplerName,
        boolean bilinear,
        Supplier<GpuTextureView> texture,
        PostPass.Input fallback
) implements PostPass.Input {

    @Override
    public void addToPass(FramePass pass, Map<Identifier, ResourceHandle<RenderTarget>> internalTargets) {
        // Only the displaced input can know about frame graph dependencies; if we are shadowing it
        // we still have to declare them, or the target it reads from may not have been drawn yet.
        this.fallback.addToPass(pass, internalTargets);
    }

    @Override
    public void cleanup(Map<Identifier, ResourceHandle<RenderTarget>> internalTargets) {
        this.fallback.cleanup(internalTargets);
    }

    @Override
    public GpuTextureView texture(Map<Identifier, ResourceHandle<RenderTarget>> internalTargets) {
        GpuTextureView view = this.texture.get();
        return view != null ? view : this.fallback.texture(internalTargets);
    }
}
