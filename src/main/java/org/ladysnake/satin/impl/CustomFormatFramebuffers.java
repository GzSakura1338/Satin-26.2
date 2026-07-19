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

import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import org.apiguardian.api.API;
import org.jetbrains.annotations.Nullable;

/**
 * Creates framebuffers whose colour attachment is something other than {@code RGBA8}.
 *
 * <p>A framebuffer hardcodes its colour format, and 8 bits per channel is not enough to accumulate
 * into or to store values outside {@code [0, 1]} - which is what an HDR or data-carrying effect
 * needs. There is no argument to pass the format through, so it is handed to the framebuffer out of
 * band: set here, picked up in {@link org.ladysnake.satin.mixin.client.gl.CustomFormatFramebufferMixin}
 * while the framebuffer allocates its texture.
 */
@API(status = API.Status.EXPERIMENTAL)
public final class CustomFormatFramebuffers {
    private static final ThreadLocal<GpuFormat> FORMAT = new ThreadLocal<>();

    private CustomFormatFramebuffers() {
    }

    /**
     * Creates a framebuffer with the given colour format.
     */
    @API(status = API.Status.EXPERIMENTAL)
    public static RenderTarget create(@Nullable String name, int width, int height, boolean useDepth, GpuFormat format) {
        FORMAT.set(format);
        try {
            return new TextureTarget(name, width, height, useDepth, format);
        } finally {
            FORMAT.remove();
        }
    }

    /**
     * @return the format the framebuffer being created was asked for, or {@code null} for the default
     */
    public static @Nullable GpuFormat getCustomFormat() {
        return FORMAT.get();
    }
}
