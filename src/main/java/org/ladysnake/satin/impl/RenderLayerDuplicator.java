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
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Clones a {@link RenderType}, letting the caller change part of how it draws.
 *
 * <p>Satin's whole render layer story is "take the layer the game already uses for this thing, and
 * change one thing about it": draw it into my framebuffer, or draw it with my shader. Everything that
 * makes a layer what it is now lives in a {@link RenderSetup}, so a copy is that setup rebuilt with
 * one field swapped.
 */
public final class RenderLayerDuplicator {
    private RenderLayerDuplicator() {
    }

    /**
     * @param base     the layer to copy
     * @param newName  a name for the copy, distinct from every other layer's
     * @param pipeline the pipeline to draw with, or {@code null} to keep {@code base}'s
     * @param op       applied to the copied setup before it is built, to change anything else
     */
    public static RenderType copy(RenderType base, String newName, @Nullable RenderPipeline pipeline, Consumer<RenderSetup.RenderSetupBuilder> op) {
        return RenderType.create(newName, copySetup(base, pipeline, op));
    }

    /**
     * Copies a layer's setup, ready to be handed to {@link RenderType#create}.
     */
    public static RenderSetup copySetup(RenderType base, @Nullable RenderPipeline pipeline, Consumer<RenderSetup.RenderSetupBuilder> op) {
        RenderSetup source = base.state;
        RenderSetup.RenderSetupBuilder builder = RenderSetup.builder(pipeline != null ? pipeline : source.pipeline);

        // The builder starts from vanilla's defaults rather than from `source`, so every field has to
        // be carried over by hand. Anything missed here quietly reverts to a default, and the copy
        // stops resembling the layer it was cloned from.
        builder.textures.putAll(source.textures);
        builder.textureTransform = source.textureTransform;
        builder.layeringTransform = source.layeringTransform;
        builder.outputTarget = source.outputTarget;
        builder.outlineProperty = source.outlineProperty;
        builder.useLightmap = source.useLightmap;
        builder.useOverlay = source.useOverlay;
        builder.affectsCrumbling = source.affectsCrumbling;
        builder.sortOnUpload = source.sortOnUpload;

        op.accept(builder);
        return builder.createRenderSetup();
    }
}
