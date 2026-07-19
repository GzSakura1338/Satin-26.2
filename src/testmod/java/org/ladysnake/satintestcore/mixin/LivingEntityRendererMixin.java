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
package org.ladysnake.satintestcore.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satinrenderlayer.SatinRenderLayerTest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Draws every living entity with Satin's custom core shader.
 *
 * <p>Test-mod only. Every living entity renderer picks its render layer here, so swapping the layer's
 * pipeline on the way out covers mobs, animals and the player in one place - which is a far better
 * stress test of the core shader path than a single hand-picked entity, since it drives the shader
 * across every texture and layer variant the game actually uses.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @ModifyReturnValue(method = "getRenderType", at = @At("RETURN"))
    private @Nullable RenderType satin$shadeEverything(@Nullable RenderType original, LivingEntityRenderState state, boolean showBody, boolean translucent, boolean showOutline) {
        if (original == null || !SatinRenderLayerTest.shadeAllEntities) {
            return original;
        }
        // Null while the shader is still loading, or if it failed to compile: fall back to the layer
        // the game picked rather than dropping the entity entirely.
        return SatinRenderLayerTest.rainbow.getRenderPipeline() == null
                ? original
                : SatinRenderLayerTest.rainbow.getRenderLayer(original);
    }
}
