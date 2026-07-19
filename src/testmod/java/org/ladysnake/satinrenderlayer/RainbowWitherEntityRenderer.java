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
package org.ladysnake.satinrenderlayer;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WitherBossRenderer;
import net.minecraft.client.renderer.entity.state.WitherRenderState;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a wither with a Satin core shader in place of the entity shader it would normally use.
 */
public class RainbowWitherEntityRenderer extends WitherBossRenderer {
    public RainbowWitherEntityRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Nullable
    @Override
    protected RenderType getRenderType(WitherRenderState state, boolean showBody, boolean translucent, boolean showOutline) {
        RenderType baseLayer = super.getRenderType(state, showBody, translucent, showOutline);
        return baseLayer == null ? null : SatinRenderLayerTest.rainbow.getRenderLayer(baseLayer);
    }
}
