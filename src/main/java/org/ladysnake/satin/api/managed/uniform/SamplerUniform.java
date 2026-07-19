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
package org.ladysnake.satin.api.managed.uniform;

import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.apiguardian.api.API;

import static org.apiguardian.api.API.Status.MAINTAINED;

/**
 * A sampler uniform, bound to a texture.
 *
 * <p>Minecraft addresses textures through {@link GpuTextureView} handles instead of raw OpenGL
 * texture names, so the {@code int}-based setters of earlier Satin versions no longer exist.
 */
@API(status = MAINTAINED)
public interface SamplerUniform {

    /**
     * Sets the value of a sampler uniform declared in json
     *
     * @param texture a texture object
     */
    @API(status = MAINTAINED, since = "1.4.0")
    void set(AbstractTexture texture);

    /**
     * Sets the value of a sampler uniform declared in json
     *
     * @param textureFbo a framebuffer which color texture will be used
     */
    @API(status = MAINTAINED, since = "1.4.0")
    void set(RenderTarget textureFbo);

    /**
     * Sets the value of a sampler uniform declared in json
     *
     * @param textureView the texture to sample from
     */
    @API(status = MAINTAINED, since = "3.0.0")
    void set(GpuTextureView textureView);
}
