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

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.resources.Identifier;
import org.ladysnake.satin.Satin;
import org.ladysnake.satin.api.event.ResolutionChangeCallback;
import org.ladysnake.satin.api.event.WorldRendererReloadCallback;
import org.ladysnake.satin.api.managed.ManagedCoreShader;
import org.ladysnake.satin.api.managed.ManagedShaderEffect;
import org.ladysnake.satin.api.managed.ShaderEffectManager;

import java.util.Set;
import java.util.function.Consumer;

public final class ReloadableShaderEffectManager implements ShaderEffectManager, ResolutionChangeCallback, WorldRendererReloadCallback {
    public static final ReloadableShaderEffectManager INSTANCE = new ReloadableShaderEffectManager();

    private final Set<ResettableManagedShaderBase<?>> managedShaders = new ReferenceOpenHashSet<>();

    @Override
    public ManagedShaderEffect manage(Identifier location) {
        return this.manage(location, s -> {
        });
    }

    @Override
    public ManagedShaderEffect manage(Identifier location, Consumer<ManagedShaderEffect> initCallback) {
        ResettableManagedShaderEffect ret = new ResettableManagedShaderEffect(location, initCallback);
        this.managedShaders.add(ret);
        return ret;
    }

    @Override
    public ManagedCoreShader manageCoreShader(Identifier location) {
        return this.manageCoreShader(location, DefaultVertexFormat.ENTITY);
    }

    @Override
    public ManagedCoreShader manageCoreShader(Identifier location, VertexFormat vertexFormat) {
        return this.manageCoreShader(location, vertexFormat, s -> {
        });
    }

    @Override
    public ManagedCoreShader manageCoreShader(Identifier location, VertexFormat vertexFormat, Consumer<ManagedCoreShader> initCallback) {
        return this.manageCoreShader(location, vertexFormat, PrimitiveTopology.QUADS, initCallback);
    }

    @Override
    public ManagedCoreShader manageCoreShader(Identifier location, VertexFormat vertexFormat, PrimitiveTopology drawMode, Consumer<ManagedCoreShader> initCallback) {
        ResettableManagedCoreShader ret = new ResettableManagedCoreShader(location, vertexFormat, drawMode, initCallback);
        this.managedShaders.add(ret);
        return ret;
    }

    @Override
    public void dispose(ManagedShaderEffect shader) {
        shader.release();
        this.managedShaders.remove(shader);
    }

    @Override
    public void dispose(ManagedCoreShader shader) {
        shader.release();
        this.managedShaders.remove(shader);
    }

    /**
     * Rebuilds every managed shader against the resources that were just (re)loaded.
     */
    public void reload(ResourceProvider shaderResources) {
        for (ResettableManagedShaderBase<?> shader : this.managedShaders) {
            shader.initializeOrLog(shaderResources);
        }
    }

    @Override
    public void onResolutionChanged(int newWidth, int newHeight) {
        this.runShaderSetup(newWidth, newHeight);
    }

    @Override
    public void onRendererReload(LevelRenderer renderer) {
        Window window = Minecraft.getInstance().getWindow();
        this.runShaderSetup(window.getWidth(), window.getHeight());
    }

    private void runShaderSetup(int newWidth, int newHeight) {
        if (Satin.areShadersDisabled()) {
            return;
        }
        for (ResettableManagedShaderBase<?> shader : this.managedShaders) {
            if (shader.isInitialized()) {
                shader.setup(newWidth, newHeight);
            }
        }
    }
}
