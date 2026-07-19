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

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.UniformValue;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.List;

/**
 * A single std140 uniform block, as declared in a shader's json definition.
 *
 * <p>Minecraft uploads uniform values once, when the shader is parsed, and never touches the buffer
 * again. Satin needs them to change every frame, so it keeps the block's declared members around and
 * rewrites the whole buffer whenever any of them is {@linkplain #set assigned a new value}.
 *
 * <p>Rewriting the entire block rather than patching a single member's bytes keeps us honest about
 * std140 padding: the layout is reproduced by replaying the same {@link Std140Builder} calls
 * Minecraft itself would make, in declaration order.
 */
public final class UniformBlock {
    private final String name;
    /** Member names, in declaration order. Positionally matches {@link #values}. */
    private final List<String> memberNames;
    /** Current value of each member, starting from the defaults declared in json. */
    private final UniformValue[] values;
    /** The buffer Minecraft binds for this block when the shader draws. */
    private final GpuBuffer buffer;
    private boolean dirty;

    public UniformBlock(String name, List<String> memberNames, List<UniformValue> defaults, GpuBuffer buffer) {
        if (memberNames.size() != defaults.size()) {
            throw new IllegalArgumentException(
                    "Uniform block " + name + " declares " + memberNames.size() + " names but " + defaults.size() + " values");
        }
        this.name = name;
        this.memberNames = memberNames;
        this.values = defaults.toArray(new UniformValue[0]);
        this.buffer = buffer;
    }

    public String getName() {
        return this.name;
    }

    /**
     * @return the index of {@code memberName} within this block, or {@code -1} if it declares no such member
     */
    public int indexOf(String memberName) {
        return this.memberNames.indexOf(memberName);
    }

    /**
     * @return the type {@code index} was declared with in json
     */
    public UniformValue.Type typeOf(int index) {
        return this.values[index].type();
    }

    /**
     * Assigns a new value to a member. The block is only re-uploaded if the value actually changed,
     * so callers may set the same value every frame without incurring GPU traffic.
     */
    public void set(int index, UniformValue value) {
        if (!value.equals(this.values[index])) {
            this.values[index] = value;
            this.dirty = true;
        }
    }

    /**
     * Uploads the block to the GPU if any member changed since the last call.
     *
     * <p>Must run on the render thread, with a GPU device available.
     */
    public void upload() {
        if (!this.dirty) {
            return;
        }
        this.dirty = false;

        Std140SizeCalculator size = new Std140SizeCalculator();
        for (UniformValue value : this.values) {
            value.addSize(size);
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder builder = Std140Builder.onStack(stack, size.get());
            for (UniformValue value : this.values) {
                value.writeTo(builder);
            }
            ByteBuffer data = builder.get();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.buffer.slice(0, data.remaining()), data);
        }
    }

    /**
     * Marks the block as needing a re-upload, e.g. after the shader was reloaded and the buffer's
     * contents fell back to the json defaults.
     */
    public void markDirty() {
        this.dirty = true;
    }

    /**
     * Builds the {@link UniformValue} that carries {@code components} in the type {@code index} was
     * declared with, so that a caller may set an {@code ivec3} uniform with floats and vice versa.
     *
     * @param components the value, laid out as it would be in GLSL (column-major for matrices)
     * @return the converted value, or {@code null} if the declared type needs a different number of components
     */
    public @Nullable UniformValue convert(int index, float[] components) {
        UniformValue.Type type = this.typeOf(index);
        return switch (type) {
            case INT -> components.length == 1 ? new UniformValue.IntUniform((int) components[0]) : null;
            case FLOAT -> components.length == 1 ? new UniformValue.FloatUniform(components[0]) : null;
            case VEC2 -> components.length == 2
                    ? new UniformValue.Vec2Uniform(new org.joml.Vector2f(components[0], components[1]))
                    : null;
            case VEC3 -> components.length == 3
                    ? new UniformValue.Vec3Uniform(new org.joml.Vector3f(components[0], components[1], components[2]))
                    : null;
            case IVEC3 -> components.length == 3
                    ? new UniformValue.IVec3Uniform(new org.joml.Vector3i((int) components[0], (int) components[1], (int) components[2]))
                    : null;
            case VEC4 -> components.length == 4
                    ? new UniformValue.Vec4Uniform(new org.joml.Vector4f(components[0], components[1], components[2], components[3]))
                    : null;
            case MATRIX4X4 -> components.length == 16
                    ? new UniformValue.Matrix4x4Uniform(new org.joml.Matrix4f().set(components))
                    : null;
        };
    }

    /**
     * @return how many components the declared type of {@code index} expects
     */
    public int componentCount(int index) {
        return switch (this.typeOf(index)) {
            case INT, FLOAT -> 1;
            case VEC2 -> 2;
            case VEC3, IVEC3 -> 3;
            case VEC4 -> 4;
            case MATRIX4X4 -> 16;
        };
    }
}
