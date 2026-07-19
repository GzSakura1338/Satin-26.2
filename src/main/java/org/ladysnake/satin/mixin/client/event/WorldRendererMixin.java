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
package org.ladysnake.satin.mixin.client.event;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.ladysnake.satin.api.event.PostWorldRenderCallbackV3;
import org.ladysnake.satin.api.experimental.ReadableDepthFramebuffer;
import org.ladysnake.satin.impl.WorldMatrices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.spongepowered.asm.mixin.injection.At.Shift.AFTER;

/**
 * Satin's post-world-render event and the CPU copies of the world matrices.
 *
 * <p>Once the frame graph has been executed the world — and nothing but the world — is on screen and
 * in the depth buffer. Anything later (hand, GUI) would spoil a depth copy for effects that read it,
 * so this is where Satin freezes the depth map and fires {@link PostWorldRenderCallbackV3}.
 */
@Mixin(LevelRenderer.class)
public abstract class WorldRendererMixin {
    /**
     * Right after {@code FrameGraphBuilder.execute} returns: the world is fully drawn. The world is no
     * longer drawn through a {@code PoseStack}, and 26.2 uploads the projection straight to a GPU
     * buffer, so Satin keeps its own CPU copy of the matrices here for effects that unproject depth.
     */
    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;execute(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder$Inspector;)V",
                    shift = AFTER
            )
    )
    private void hookPostWorldRender(
            GraphicsResourceAllocator allocator,
            DeltaTracker tickCounter,
            boolean renderBlockOutline,
            CameraRenderState cameraState,
            Matrix4fc projectionMatrix,
            GpuBufferSlice fogBuffer,
            Vector4f fogColor,
            boolean renderSky,
            CallbackInfo ci
    ) {
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        // The world's model-view is just the camera's rotation; positions reach shaders as
        // camera-relative offsets. Effects reading depth also read WorldMatrices.getModelViewMatrix().
        Matrix4f modelView = camera.getViewRotationMatrix(new Matrix4f());
        Matrix4f projection = new Matrix4f(projectionMatrix);
        WorldMatrices.update(projection, modelView);

        ReadableDepthFramebuffer.getMain().freezeDepthMap();

        PostWorldRenderCallbackV3.EVENT.invoker().onWorldRendered(
                new PoseStack(),
                projection,
                modelView,
                camera,
                tickCounter.getGameTimeDeltaPartialTick(true)
        );
    }
}
