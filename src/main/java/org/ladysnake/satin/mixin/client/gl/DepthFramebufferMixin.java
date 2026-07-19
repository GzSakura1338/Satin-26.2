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
package org.ladysnake.satin.mixin.client.gl;

import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satin.api.experimental.ReadableDepthFramebuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderTarget.class)
public abstract class DepthFramebufferMixin implements ReadableDepthFramebuffer {
    @Shadow
    @Final
    public boolean useDepth;

    @Shadow
    public int width;

    @Shadow
    public int height;

    @Shadow
    public abstract @Nullable GpuTexture getDepthTexture();

    @Unique
    private @Nullable GpuTexture satin$stillDepthTexture;

    @Unique
    private @Nullable GpuTextureView satin$stillDepthView;

    /**
     * The copy lives and dies with the framebuffer's own depth attachment, so it is allocated here
     * and matches its size - a resize deletes and re-inits the framebuffer, taking this with it.
     */
    @Inject(method = "createBuffers", at = @At("RETURN"))
    private void satin$createStillDepthTexture(int width, int height, CallbackInfo ci) {
        if (!this.useDepth) {
            return;
        }

        GpuDevice device = RenderSystem.getDevice();
        // Usage 15 is what Minecraft asks for on its own depth attachment: sampleable, renderable,
        // and valid as both source and destination of a copy. D32_FLOAT matches the framebuffer's own
        // depth format (Minecraft uses a reversed depth buffer in 26.2).
        this.satin$stillDepthTexture = device.createTexture(() -> "Satin still depth", 15, GpuFormat.D32_FLOAT, width, height, 1, 1);
        this.satin$stillDepthView = device.createTextureView(this.satin$stillDepthTexture);
    }

    @Inject(method = "destroyBuffers", at = @At("HEAD"))
    private void satin$deleteStillDepthTexture(CallbackInfo ci) {
        if (this.satin$stillDepthView != null) {
            this.satin$stillDepthView.close();
            this.satin$stillDepthView = null;
        }
        if (this.satin$stillDepthTexture != null) {
            this.satin$stillDepthTexture.close();
            this.satin$stillDepthTexture = null;
        }
    }

    @Override
    public @Nullable GpuTextureView getStillDepthMap() {
        return this.satin$stillDepthView;
    }

    @Override
    public void freezeDepthMap() {
        GpuTexture depth = this.getDepthTexture();
        if (depth == null || this.satin$stillDepthTexture == null) {
            return;
        }

        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
                depth, this.satin$stillDepthTexture, 0, 0, 0, 0, 0, this.width, this.height);
    }
}
