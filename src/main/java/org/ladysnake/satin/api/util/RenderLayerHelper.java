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
package org.ladysnake.satin.api.util;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.apiguardian.api.API;
import org.ladysnake.satin.impl.RenderLayerDuplicator;

import java.util.function.Consumer;

import static org.apiguardian.api.API.Status.EXPERIMENTAL;

@API(status = EXPERIMENTAL, since = "1.4.0")
public final class RenderLayerHelper {
    private RenderLayerHelper() {
    }

    /**
     * Copies an existing {@link RenderType}, changing whatever {@code op} changes.
     *
     * <p>The builder handed to {@code op} starts out describing {@code base} exactly, so only the
     * fields {@code op} touches differ in the result.
     *
     * <p>Render layers are compared by identity throughout the rendering code, so a copy should be
     * made once and held on to, never rebuilt per frame.
     *
     * @param base    the layer to copy
     * @param newName a name for the copy; must not collide with another layer's
     * @param op      applied to the copied setup before the new layer is built
     * @return a layer that draws like {@code base}, with {@code op}'s changes applied
     */
    @API(status = EXPERIMENTAL, since = "1.4.0")
    public static RenderType copy(RenderType base, String newName, Consumer<RenderSetup.RenderSetupBuilder> op) {
        return RenderLayerDuplicator.copy(base, newName, null, op);
    }

    /**
     * Copies the settings of an existing {@link RenderType}, changing whatever {@code op} changes.
     *
     * @see #copy(RenderType, String, Consumer)
     */
    @API(status = EXPERIMENTAL, since = "1.4.0")
    public static RenderSetup copySetup(RenderType base, Consumer<RenderSetup.RenderSetupBuilder> op) {
        return RenderLayerDuplicator.copySetup(base, null, op);
    }
}
