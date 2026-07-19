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

import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.ladysnake.satin.api.event.EntitiesPostRenderCallback;
import org.ladysnake.satin.api.event.EntitiesPreRenderCallback;
import org.ladysnake.satin.api.event.WorldRendererReloadCallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Satin's entity-render and renderer-reload events.
 *
 * <p>Since 1.21.9 the world is not drawn inline: renderers first extract what they want to draw into
 * render states, a frame graph is built from those, and only then does anything reach the GPU. In
 * 26.2 that extraction moved out of {@code LevelRenderer} into {@link LevelExtractor}. So "before
 * entities are rendered" now means "before entity render states are collected" — which is still the
 * moment a listener has to have set its uniforms and chosen its render layers by, since that is when
 * entity renderers pick them.
 */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @Inject(method = "extractVisibleEntities", at = @At("HEAD"))
    private void firePreRenderEntities(Camera camera, Frustum frustum, DeltaTracker tickCounter, LevelRenderState state, CallbackInfo ci) {
        EntitiesPreRenderCallback.EVENT.invoker()
                .beforeEntitiesRender(camera, frustum, tickCounter.getGameTimeDeltaPartialTick(false));
    }

    @Inject(method = "extractVisibleEntities", at = @At("RETURN"))
    private void firePostRenderEntities(Camera camera, Frustum frustum, DeltaTracker tickCounter, LevelRenderState state, CallbackInfo ci) {
        EntitiesPostRenderCallback.EVENT.invoker()
                .onEntitiesRendered(camera, frustum, tickCounter.getGameTimeDeltaPartialTick(false));
    }

    /**
     * {@code allChanged} is what {@code LevelRenderer.reload()} used to be — it moved onto the
     * extractor in 26.2. Fired when video settings change or the player joins a world.
     */
    @Inject(method = "allChanged", at = @At("RETURN"))
    private void onRendererReload(CallbackInfo ci) {
        WorldRendererReloadCallback.EVENT.invoker().onRendererReload(Minecraft.getInstance().levelRenderer);
    }
}
