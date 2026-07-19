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

import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.jetbrains.annotations.Nullable;
import org.ladysnake.satin.api.managed.uniform.SamplerUniformV2;

import java.util.function.Supplier;

/**
 * Redirects a sampler declared in a shader's json to a texture of the caller's choosing.
 *
 * <p>The uniform registers <em>itself</em> as the texture source when it binds, so later {@code set}
 * calls only swap the source out - no rebinding, and no need for the caller to set the sampler again
 * after a resource reload.
 *
 * <p>Textures are resolved once per frame rather than captured at {@code set} time, so a binding
 * survives the underlying texture being reallocated (as framebuffer attachments are, on resize).
 */
public final class ManagedSamplerUniform extends ManagedUniformBase implements SamplerUniformV2, Supplier<GpuTextureView> {
    private @Nullable Supplier<GpuTextureView> source;

    public ManagedSamplerUniform(String name) {
        super(name);
    }

    @Override
    public boolean findUniformTargets(SatinShader shader) {
        return shader.bindSampler(this.name, this);
    }

    @Override
    public void clearUniformTargets() {
        // The shader drops its reference to us when it releases its passes; nothing to undo here.
    }

    @Override
    public @Nullable GpuTextureView get() {
        return this.source == null ? null : this.source.get();
    }

    @Override
    public void set(AbstractTexture texture) {
        this.source = texture::getTextureView;
    }

    @Override
    public void set(RenderTarget textureFbo) {
        this.source = textureFbo::getColorTextureView;
    }

    @Override
    public void set(GpuTextureView textureView) {
        this.source = () -> textureView;
    }

    @Override
    public void set(Supplier<GpuTextureView> textureSupplier) {
        this.source = textureSupplier;
    }
}
