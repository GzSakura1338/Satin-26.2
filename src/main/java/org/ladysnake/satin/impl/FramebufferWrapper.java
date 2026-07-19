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

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satin.Satin;
import org.ladysnake.satin.api.managed.ManagedFramebuffer;
import org.ladysnake.satin.mixin.client.gl.AccessiblePassesShaderEffect;
import org.joml.Vector4f;

import java.util.function.Supplier;

/**
 * One of a post effect's own render targets, exposed so callers can draw into it and sample from it.
 *
 * <p>Only targets declared {@code "persistent": true} can be wrapped. Minecraft allocates the others
 * from the frame graph and reclaims them the moment the frame ends, so nothing outlives the frame to
 * be wrapped.
 *
 * <p>The framebuffer is looked up on every access rather than cached, because a persistent target is
 * not allocated when the effect loads - it is allocated the first time the effect renders. Caching it
 * at load time would pin {@code null} forever.
 */
public final class FramebufferWrapper implements ManagedFramebuffer {
    private final String name;
    private final Identifier targetId;
    private final Supplier<@Nullable PostChain> effect;
    private final RenderLayerSupplier renderLayerSupplier;

    /** Only to keep the "no such target" warning from being logged once per frame. */
    private boolean warned;

    FramebufferWrapper(String name, Supplier<@Nullable PostChain> effect) {
        this.name = name;
        this.targetId = Identifier.parse(name);
        this.effect = effect;
        this.renderLayerSupplier = RenderLayerSupplier.framebuffer(
                name + System.identityHashCode(this),
                this::getFramebuffer
        );
    }

    /**
     * Called when the effect reloads: drops the render layers built against the old framebuffer.
     */
    void onEffectReloaded() {
        this.warned = false;
        this.renderLayerSupplier.invalidate();
    }

    public String getName() {
        return this.name;
    }

    @Override
    public @Nullable RenderTarget getFramebuffer() {
        PostChain processor = this.effect.get();
        if (processor == null) {
            return null;
        }

        RenderTarget framebuffer = ((AccessiblePassesShaderEffect) processor).getFramebuffers().get(this.targetId);
        if (framebuffer == null && !this.warned) {
            this.warned = true;
            Satin.LOGGER.warn(
                    "No persistent target framebuffer found with name {}. A target must be declared with \"persistent\": true to be usable from code.",
                    this.name);
        }
        return framebuffer;
    }

    @Override
    public void copyDepthFrom(RenderTarget buffer) {
        RenderTarget target = this.getFramebuffer();
        if (target != null) {
            target.copyDepthFrom(buffer);
        }
    }

    @Override
    public void draw() {
        RenderTarget target = this.getFramebuffer();
        if (target != null) {
            // blitAndBlendToTexture draws the receiver into the destination, alpha-blended - which is
            // what compositing a Satin target back over the scene wants. The destination is the game's
            // main render target: its colour attachment is drawn into and its depth attachment reused.
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            target.blitAndBlendToTexture(main.getColorTextureView(), main.getDepthTextureView());
        }
    }

    @Override
    public void clear() {
        RenderTarget target = this.getFramebuffer();
        if (target == null) {
            return;
        }

        GpuTexture color = target.getColorTexture();
        GpuTexture depth = target.getDepthTexture();
        if (color == null) {
            return;
        }

        // 26.2 uses a reversed depth buffer, so the cleared (far) depth value is 0.0, not 1.0.
        Vector4f clearColor = new Vector4f(0.0F, 0.0F, 0.0F, 0.0F);
        if (depth != null) {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(color, clearColor, depth, 0.0);
        } else {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(color, clearColor);
        }
    }

    @Override
    public RenderType getRenderLayer(RenderType baseLayer) {
        return this.renderLayerSupplier.getRenderLayer(baseLayer);
    }
}
