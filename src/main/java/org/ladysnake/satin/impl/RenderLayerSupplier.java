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

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Hands out derived render layers, one per layer it is asked to derive from.
 *
 * <p>Layers are cached because they are identity-compared all over the rendering code - a fresh copy
 * on every call would defeat vertex consumer batching and quietly tank performance.
 */
public final class RenderLayerSupplier {
    private final Map<RenderType, RenderType> cache = new HashMap<>();
    private final String uniqueName;
    private final @Nullable Supplier<RenderPipeline> pipeline;
    private final Consumer<RenderSetup.RenderSetupBuilder> transform;

    private RenderLayerSupplier(String uniqueName, @Nullable Supplier<RenderPipeline> pipeline, Consumer<RenderSetup.RenderSetupBuilder> transform) {
        this.uniqueName = uniqueName;
        this.pipeline = pipeline;
        this.transform = transform;
    }

    /**
     * Layers that draw into {@code framebuffer} instead of wherever the base layer drew.
     */
    public static RenderLayerSupplier framebuffer(String name, Supplier<@Nullable RenderTarget> framebuffer) {
        OutputTarget target = new OutputTarget(name + "_target", () -> {
            RenderTarget resolved = framebuffer.get();
            // A Satin target only exists once its effect has loaded. Falling back to the main
            // framebuffer keeps a draw against an unloaded effect from crashing the game.
            return resolved != null ? resolved : OutputTarget.MAIN_TARGET.getRenderTarget();
        });
        return new RenderLayerSupplier(name, null, builder -> builder.setOutputTarget(target));
    }

    /**
     * Layers that draw with {@code pipeline} instead of the base layer's shader.
     */
    public static RenderLayerSupplier pipeline(String name, Supplier<RenderPipeline> pipeline) {
        return new RenderLayerSupplier(name, pipeline, builder -> {
        });
    }

    public RenderType getRenderLayer(RenderType baseLayer) {
        return this.cache.computeIfAbsent(baseLayer, base -> RenderLayerDuplicator.copy(
                base,
                base + "_" + this.uniqueName,
                this.pipeline == null ? null : this.pipeline.get(),
                this.transform
        ));
    }

    /**
     * Drops the cached copies, so the next request rebuilds them against the shader that was just
     * reloaded rather than one whose pipeline has been thrown away.
     */
    public void invalidate() {
        this.cache.clear();
    }
}
