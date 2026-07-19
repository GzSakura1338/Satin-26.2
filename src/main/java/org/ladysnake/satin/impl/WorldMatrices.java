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

import org.joml.Matrix4f;

/**
 * The matrices the world was last drawn with.
 *
 * <p>{@code RenderSystem} used to hand out the current projection matrix; it now uploads it straight
 * to a GPU buffer and keeps no readable copy. Effects that unproject - reconstructing a world
 * position from a depth sample, mostly - still need it on the CPU, so Satin keeps its own copy from
 * the values {@code WorldRenderer} was called with.
 */
public final class WorldMatrices {
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f MODEL_VIEW = new Matrix4f();

    private WorldMatrices() {
    }

    public static void update(Matrix4f projection, Matrix4f modelView) {
        PROJECTION.set(projection);
        MODEL_VIEW.set(modelView);
    }

    /**
     * @return the projection matrix the world was last drawn with. Do not mutate.
     */
    public static Matrix4f getProjectionMatrix() {
        return PROJECTION;
    }

    /**
     * @return the model view matrix the world was last drawn with. Do not mutate.
     */
    public static Matrix4f getModelViewMatrix() {
        return MODEL_VIEW;
    }
}
