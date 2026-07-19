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
package org.ladysnake.satin.mixin.client.render;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.IndexType;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderPass;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import org.ladysnake.satin.impl.SatinCoreShaders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.spongepowered.asm.mixin.injection.At.Shift.AFTER;

/**
 * Teaches render layer draws about the uniform blocks Satin core shaders declare.
 *
 * <p>Minecraft binds the blocks it knows about - transforms, fog, lighting - and stops there, which
 * leaves a Satin pipeline's own uniforms unbound and reading whatever was in the slot last.
 *
 * <p>A render layer's actual drawing now happens through {@link PreparedRenderType#drawFromBuffer}, so
 * that is where the uniforms have to be uploaded and bound.
 */
@Mixin(PreparedRenderType.class)
public abstract class RenderLayerDrawMixin {
    /**
     * Uploads pending uniform values before the pass opens: the GL backend refuses buffer writes for
     * as long as a render pass is open, so this cannot wait until we have the pass in hand.
     */
    @Inject(
            method = "drawFromBuffer(Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;III)V",
            at = @At("HEAD")
    )
    private void satin$uploadUniforms(GpuBuffer vertexBuffer, GpuBuffer indexBuffer, IndexType indexType, int firstIndex, int indexCount, int instanceCount, CallbackInfo ci) {
        SatinCoreShaders.uploadUniforms(((PreparedRenderType) (Object) this).pipeline());
    }

    @Inject(
            method = "drawFromBuffer(Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/buffers/GpuBuffer;Lcom/mojang/blaze3d/IndexType;III)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;bindDefaultUniforms(Lcom/mojang/blaze3d/systems/RenderPass;)V",
                    shift = AFTER
            )
    )
    private void satin$bindUniforms(GpuBuffer vertexBuffer, GpuBuffer indexBuffer, IndexType indexType, int firstIndex, int indexCount, int instanceCount, CallbackInfo ci, @Local RenderPass renderPass) {
        SatinCoreShaders.bindUniforms(((PreparedRenderType) (Object) this).pipeline(), renderPass);
    }
}
