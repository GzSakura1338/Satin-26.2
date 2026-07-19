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

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satin.impl.CustomFormatFramebuffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderTarget.class)
public abstract class CustomFormatFramebufferMixin {
    /**
     * Remembered per framebuffer rather than read from the thread-local at texture creation time,
     * because a resize re-runs {@code createBuffers} long after whoever asked for the format has returned.
     */
    @Unique
    private @Nullable GpuFormat satin$format;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void satin$captureFormat(String name, boolean useDepth, GpuFormat format, CallbackInfo ci) {
        this.satin$format = CustomFormatFramebuffers.getCustomFormat();
    }

    /**
     * The colour attachment is the second texture {@code createBuffers} creates - the depth one comes
     * first, and must keep its depth format - so the slice starts after depth is done with.
     */
    @ModifyArg(
            method = "createBuffers",
            slice = @Slice(
                    from = @At(value = "FIELD", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;depthTextureView:Lcom/mojang/blaze3d/textures/GpuTextureView;")
            ),
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/GpuDevice;createTexture(Ljava/util/function/Supplier;ILcom/mojang/blaze3d/GpuFormat;IIII)Lcom/mojang/blaze3d/textures/GpuTexture;"
            ),
            index = 2
    )
    private GpuFormat satin$overrideColorFormat(GpuFormat format) {
        return this.satin$format != null ? this.satin$format : format;
    }
}
