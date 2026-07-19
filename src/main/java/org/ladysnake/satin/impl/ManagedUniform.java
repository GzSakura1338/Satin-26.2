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

import net.minecraft.client.renderer.UniformValue;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.ladysnake.satin.Satin;
import org.ladysnake.satin.api.managed.uniform.Uniform1f;
import org.ladysnake.satin.api.managed.uniform.Uniform1i;
import org.ladysnake.satin.api.managed.uniform.Uniform2f;
import org.ladysnake.satin.api.managed.uniform.Uniform2i;
import org.ladysnake.satin.api.managed.uniform.Uniform3f;
import org.ladysnake.satin.api.managed.uniform.Uniform3i;
import org.ladysnake.satin.api.managed.uniform.Uniform4f;
import org.ladysnake.satin.api.managed.uniform.Uniform4i;
import org.ladysnake.satin.api.managed.uniform.UniformMat4;

import java.util.ArrayList;
import java.util.List;

/**
 * A uniform that Satin writes into every std140 block declaring it.
 *
 * <p>The same name may appear in several passes of a post effect; a write goes to all of them, which
 * is what lets a caller set {@code Radius} once and have every blur pass pick it up.
 *
 * <p>Values are converted to the type the json declared rather than the type of the setter that was
 * called, so {@code setUniformValue("ViewPort", 0, 0, w, h)} works against a {@code vec4} uniform.
 */
public final class ManagedUniform extends ManagedUniformBase implements
        Uniform1i, Uniform2i, Uniform3i, Uniform4i,
        Uniform1f, Uniform2f, Uniform3f, Uniform4f,
        UniformMat4 {

    /** How many components the caller intends to write, used to catch json/code mismatches early. */
    private final int count;
    private final List<Target> targets = new ArrayList<>();
    /** Retained so that a uniform set before the shader loaded still lands once it does. */
    private float @Nullable [] lastSet;

    public ManagedUniform(String name, int count) {
        super(name);
        this.count = count;
    }

    @Override
    public boolean findUniformTargets(SatinShader shader) {
        this.targets.clear();

        for (UniformBlock block : shader.getUniformBlocks()) {
            int index = block.indexOf(this.name);
            if (index < 0) {
                continue;
            }
            int declared = block.componentCount(index);
            if (declared != this.count) {
                Satin.LOGGER.error(
                        "Uniform {} is declared as {} ({} components) in block {}, but is being set with {} components",
                        this.name, block.typeOf(index).getSerializedName(), declared, block.getName(), this.count);
                continue;
            }
            this.targets.add(new Target(block, index));
        }

        if (this.targets.isEmpty()) {
            return false;
        }
        // A reload resets the block to its json defaults, so replay whatever we last held.
        if (this.lastSet != null) {
            this.write(this.lastSet);
        }
        return true;
    }

    @Override
    public void clearUniformTargets() {
        this.targets.clear();
    }

    private void write(float[] components) {
        this.lastSet = components;

        for (Target target : this.targets) {
            UniformValue value = target.block.convert(target.index, components);
            if (value != null) {
                target.block.set(target.index, value);
            }
        }
    }

    @Override
    public void set(int value) {
        this.write(new float[]{value});
    }

    @Override
    public void set(int value0, int value1) {
        this.write(new float[]{value0, value1});
    }

    @Override
    public void set(int value0, int value1, int value2) {
        this.write(new float[]{value0, value1, value2});
    }

    @Override
    public void set(int value0, int value1, int value2, int value3) {
        this.write(new float[]{value0, value1, value2, value3});
    }

    @Override
    public void set(float value) {
        this.write(new float[]{value});
    }

    @Override
    public void set(float value0, float value1) {
        this.write(new float[]{value0, value1});
    }

    @Override
    public void set(float value0, float value1, float value2) {
        this.write(new float[]{value0, value1, value2});
    }

    @Override
    public void set(float value0, float value1, float value2, float value3) {
        this.write(new float[]{value0, value1, value2, value3});
    }

    @Override
    public void set(Vector2f value) {
        this.write(new float[]{value.x(), value.y()});
    }

    @Override
    public void set(Vector3f value) {
        this.write(new float[]{value.x(), value.y(), value.z()});
    }

    @Override
    public void set(Vector4f value) {
        this.write(new float[]{value.x(), value.y(), value.z(), value.w()});
    }

    @Override
    public void set(Matrix4f value) {
        float[] components = new float[16];
        value.get(components);
        this.write(components);
    }

    @Override
    public void setFromArray(float[] values) {
        if (values.length != 16) {
            throw new IllegalArgumentException("Expected 16 values for a mat4, got " + values.length);
        }
        this.write(values.clone());
    }

    private record Target(UniformBlock block, int index) {
    }
}
