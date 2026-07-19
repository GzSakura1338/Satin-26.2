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

import com.mojang.blaze3d.resource.CrossFrameResourcePool;

public interface SatinGameRenderer {
    /**
     * The allocator Minecraft runs its own post effects through.
     *
     * <p>Rendering a post effect means running a frame graph, and a frame graph needs somewhere to
     * borrow framebuffers from. Reusing the game's pool keeps Satin's effects sharing scratch targets
     * with vanilla's instead of hoarding a second set for the lifetime of the game.
     *
     * <p>Typed as the concrete {@link CrossFrameResourcePool} rather than the
     * {@code GraphicsResourceAllocator} it implements, because a mixin accessor has to match the
     * field's declared type exactly.
     */
    CrossFrameResourcePool satin$getPool();
}
