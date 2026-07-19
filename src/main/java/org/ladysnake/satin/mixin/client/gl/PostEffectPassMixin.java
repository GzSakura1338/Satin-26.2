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

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.resources.Identifier;
import org.ladysnake.satin.impl.SatinPostEffectPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

@Mixin(PostPass.class)
public abstract class PostEffectPassMixin implements SatinPostEffectPass {
    @Unique
    private Map<String, List<UniformValue>> satin$uniformDeclarations = Map.of();

    @Override
    @Accessor("customUniforms")
    public abstract Map<String, GpuBuffer> satin$getUniformBuffers();

    @Override
    @Accessor("inputs")
    public abstract List<PostPass.Input> satin$getSamplers();

    @Override
    @Accessor("pipeline")
    public abstract RenderPipeline satin$getPipeline();

    @Override
    public Map<String, List<UniformValue>> satin$getUniformDeclarations() {
        return this.satin$uniformDeclarations;
    }

    /**
     * The declared values are consumed to fill the GPU buffers and then dropped. Satin needs them to
     * rebuild a block whose members it has only partly overridden, so hold on to them.
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void satin$captureUniformDeclarations(
            RenderPipeline pipeline,
            Identifier outputTargetId,
            Map<String, List<UniformValue>> uniforms,
            List<PostPass.Input> inputs,
            CallbackInfo ci
    ) {
        this.satin$uniformDeclarations = uniforms;
    }

    /**
     * Minecraft uploads a pass's uniform block once and never writes to it again, so it asks for a
     * buffer that is only ever read. Satin rewrites those blocks every frame, and the GL backend
     * refuses to copy into a buffer that was not declared as a copy destination.
     */
    @ModifyArg(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/GpuDevice;createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/blaze3d/buffers/GpuBuffer;"
            ),
            index = 1
    )
    private int satin$makeUniformBuffersWritable(int usage) {
        return usage | GpuBuffer.USAGE_COPY_DST;
    }
}
