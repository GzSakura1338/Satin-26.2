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
package org.ladysnake.satindepthtest;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.ladysnake.satin.api.event.PostWorldRenderCallbackV2;
import org.ladysnake.satin.api.event.ShaderEffectRenderCallback;
import org.ladysnake.satin.api.experimental.ReadableDepthFramebuffer;
import org.ladysnake.satin.api.managed.ManagedShaderEffect;
import org.ladysnake.satin.api.managed.ShaderEffectManager;
import org.ladysnake.satin.api.managed.uniform.Uniform1f;
import org.ladysnake.satin.api.managed.uniform.Uniform3f;
import org.ladysnake.satin.api.managed.uniform.UniformMat4;
import org.ladysnake.satin.api.util.GlMatrices;

/**
 * Reads the scene's depth back to place a ripple in the world.
 *
 * <p>Exercises what a depth-reading effect needs from Satin: the frozen depth map, a sampler pointed
 * at it from code, and uniforms of several shapes (float, vec3, vec4, mat4).
 */
public class DepthFx implements PostWorldRenderCallbackV2, ShaderEffectRenderCallback, ClientTickEvents.EndTick {
    public static final Identifier FANCY_NIGHT_SHADER_ID = Identifier.fromNamespaceAndPath(SatinDepthTest.MOD_ID, "rainbow_ping");
    public static final DepthFx INSTANCE = new DepthFx();

    private final Minecraft mc = Minecraft.getInstance();

    final ManagedShaderEffect testShader = ShaderEffectManager.getInstance().manage(FANCY_NIGHT_SHADER_ID, shader -> {
        // Resolved every frame rather than captured once: the depth copy is reallocated whenever the
        // window is resized, and a captured handle would go stale.
        shader.findSampler("Depth").set(() -> ReadableDepthFramebuffer.getMain().getStillDepthMap());
        shader.setUniformValue("ViewPort", 0, 0, this.mc.getWindow().getWidth(), this.mc.getWindow().getHeight());
    });

    private final Uniform1f uniformSTime = this.testShader.findUniform1f("STime");
    private final UniformMat4 uniformInverseTransformMatrix = this.testShader.findUniformMat4("InverseTransformMatrix");
    private final Uniform3f uniformCameraPosition = this.testShader.findUniform3f("CameraPosition");
    private final Uniform3f uniformCenter = this.testShader.findUniform3f("Center");

    private final Matrix4f inverseTransform = new Matrix4f();
    private int ticks;

    @Override
    public void onEndTick(Minecraft client) {
        if (!client.isPaused()) {
            this.ticks++;
        }
    }

    @Override
    public void onWorldRendered(PoseStack matrices, Camera camera, float tickDelta) {
        this.uniformSTime.set((this.ticks + tickDelta) / 20f);
        this.uniformInverseTransformMatrix.set(GlMatrices.getInverseTransformMatrix(this.inverseTransform));

        Vec3 cameraPos = camera.position();
        this.uniformCameraPosition.set((float) cameraPos.x, (float) cameraPos.y, (float) cameraPos.z);

        Entity focused = camera.entity();
        if (focused != null) {
            Vec3 center = focused.getPosition(tickDelta);
            this.uniformCenter.set((float) center.x, (float) center.y, (float) center.z);
        }
    }

    @Override
    public void renderShaderEffects(float tickDelta) {
        this.testShader.render(tickDelta);
    }
}
