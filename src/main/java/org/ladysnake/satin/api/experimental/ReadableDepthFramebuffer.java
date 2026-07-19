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
package org.ladysnake.satin.api.experimental;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import org.apiguardian.api.API;
import org.jetbrains.annotations.Nullable;

import static org.apiguardian.api.API.Status.EXPERIMENTAL;

/**
 * A framebuffer that keeps a readable copy of its depth attachment.
 *
 * <p>The game's depth buffer is bound for writing while the world is drawn, and a shader may not
 * sample from a texture it is also writing to. Satin copies it aside once the world is done, so a
 * post effect can read scene depth.
 *
 * <p>Every {@link RenderTarget} implements this, so
 * {@code (ReadableDepthFramebuffer) Minecraft.getInstance().gameRenderer.mainRenderTarget()} always works.
 */
@API(status = EXPERIMENTAL)
public interface ReadableDepthFramebuffer {
    /**
     * The copy of the depth buffer taken once the world had finished rendering.
     *
     * <p>Bind it with {@link org.ladysnake.satin.api.managed.ManagedShaderEffect#setSamplerUniform}.
     *
     * @return the frozen depth texture, or {@code null} if this framebuffer has no depth attachment
     */
    @API(status = EXPERIMENTAL)
    @Nullable
    GpuTextureView getStillDepthMap();

    /**
     * Copies the current depth buffer into {@link #getStillDepthMap()}.
     *
     * <p>Satin does this once a frame already, right after the world is drawn - which is the moment
     * the depth buffer holds the scene and nothing else. Call it yourself only if you need a snapshot
     * at some other point.
     */
    @API(status = EXPERIMENTAL)
    void freezeDepthMap();

    /**
     * Convenience accessor for the game's main framebuffer.
     */
    @API(status = EXPERIMENTAL)
    static ReadableDepthFramebuffer getMain() {
        return (ReadableDepthFramebuffer) Minecraft.getInstance().gameRenderer.mainRenderTarget();
    }
}
