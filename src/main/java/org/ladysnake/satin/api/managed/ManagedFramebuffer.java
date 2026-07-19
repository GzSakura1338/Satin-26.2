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
package org.ladysnake.satin.api.managed;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.apiguardian.api.API;
import org.ladysnake.satin.api.util.RenderLayerHelper;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * One of a shader effect's render targets.
 *
 * <p>Drawing into one is done by handing a {@link RenderLayer} to {@link #getRenderLayer}: since
 * 1.21.5, what a draw call writes to is decided by the render layer's output target rather than by
 * a framebuffer being "bound" beforehand, so the old {@code beginWrite} has no equivalent.
 */
@API(status = API.Status.EXPERIMENTAL, since = "1.4.0")
public interface ManagedFramebuffer {
    /**
     * @return the underlying framebuffer, or {@code null} if the shader effect has not loaded or
     *         declares no persistent target by this name
     */
    @Nullable
    RenderTarget getFramebuffer();

    /**
     * Copies the depth texture from another framebuffer to this framebuffer.
     *
     * @param buffer the framebuffer to copy depth from
     */
    void copyDepthFrom(RenderTarget buffer);

    /**
     * Draws this framebuffer's colour texture into the main framebuffer.
     */
    void draw();

    /**
     * Clears the content of this framebuffer.
     */
    void clear();

    /**
     * Gets a {@link RenderLayer} that is functionally identical to {@code baseLayer}, but draws into
     * this framebuffer.
     *
     * @param baseLayer the layer to copy
     * @return a render layer targeting this framebuffer
     * @see RenderLayerHelper#copy(RenderLayer, String, Consumer)
     */
    RenderType getRenderLayer(RenderType baseLayer);
}
