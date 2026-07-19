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

public abstract class ManagedUniformBase {
    protected final String name;

    public ManagedUniformBase(String name) {
        this.name = name;
    }

    /**
     * Attaches this uniform to a freshly (re)loaded shader.
     *
     * @return {@code false} if the shader declares nothing by this name, in which case writes to
     *         this uniform are silently dropped
     */
    public abstract boolean findUniformTargets(SatinShader shader);

    /**
     * Detaches this uniform from the shader it was attached to, because that shader's GPU resources
     * are about to be released.
     */
    public abstract void clearUniformTargets();

    public String getName() {
        return this.name;
    }

    @Override
    public String toString() {
        return "%s[%s]".formatted(this.getClass().getSimpleName(), this.name);
    }
}
