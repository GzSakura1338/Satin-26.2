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

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.DeltaTracker;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satin.api.event.PickEntityShaderCallback;
import org.ladysnake.satin.api.event.ShaderEffectRenderCallback;
import org.ladysnake.satin.impl.SatinGameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static org.spongepowered.asm.mixin.injection.At.Shift.AFTER;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin implements SatinGameRenderer {
    @Shadow
    private @Nullable Identifier postEffectId;

    @Shadow
    private boolean effectActive;

    @Override
    @Accessor("resourcePool")
    public abstract CrossFrameResourcePool satin$getPool();

    /**
     * Right after the world - and vanilla's own entity post effect - have been drawn, and before the
     * GUI goes on top. The same point Satin has always rendered its effects at.
     */
    @Inject(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/LevelRenderer;doEntityOutline()V",
                    shift = AFTER
            )
    )
    private void hookShaderRender(DeltaTracker tickCounter, boolean tick, CallbackInfo ci) {
        ShaderEffectRenderCallback.EVENT.invoker().renderShaderEffects(tickCounter.getGameTimeDeltaPartialTick(tick));
    }

    /**
     * Vanilla picks a post effect for the entity being spectated (creeper, spider, enderman) and
     * nothing else. This lets mods claim the entities vanilla passed on.
     */
    @Inject(method = "checkEntityPostEffect", at = @At("RETURN"), require = 0)
    private void useCustomEntityShader(@Nullable Entity entity, CallbackInfo info) {
        if (this.postEffectId == null) {
            PickEntityShaderCallback.EVENT.invoker().pickEntityShader(entity, this::satin$setPostProcessor, () -> this.postEffectId);
        }
    }

    /**
     * {@code setPostEffect} is private, and a mixin cannot call a private method of its target
     * through a method reference, so set the fields the way it would.
     */
    private void satin$setPostProcessor(Identifier id) {
        this.postEffectId = id;
        this.effectActive = true;
    }
}
