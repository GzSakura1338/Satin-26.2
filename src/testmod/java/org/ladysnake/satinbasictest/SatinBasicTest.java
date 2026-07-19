/*
 * Satin
 * Copyright (C) 2019-2024 Ladysnake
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
package org.ladysnake.satinbasictest;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.ladysnake.satin.api.event.ShaderEffectRenderCallback;
import org.ladysnake.satin.api.managed.ManagedShaderEffect;
import org.ladysnake.satin.api.managed.ShaderEffectManager;
import org.ladysnake.satin.api.managed.uniform.Uniform4f;
import org.ladysnake.satintestcore.item.SatinTestItems;

public final class SatinBasicTest implements ClientModInitializer {
    public static final String MOD_ID = "satinbasictest";
    private static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    /** Static so that the client gametest can turn the effect on without going through the debug item. */
    public static boolean renderingBlit = false;
    // literally the same as minecraft's blit, we are just checking that custom paths work
    private static final ManagedShaderEffect testShader = ShaderEffectManager.getInstance().manage(Identifier.fromNamespaceAndPath(MOD_ID, "blit"), (effect) -> {
        LOGGER.info("Test shader got updated");
    });
    private static Uniform4f color;

    /** Lets the client gametest prove that a uniform set from code actually reaches the GPU. */
    public static void setColorModulate(float r, float g, float b, float a) {
        color.set(r, g, b, a);
    }

    @Override
    public void onInitializeClient() {
        color = testShader.findUniform4f("ColorModulate");
        ShaderEffectRenderCallback.EVENT.register(tickDelta -> {
            if (renderingBlit) {
                testShader.render(tickDelta);
            }
        });
        SatinTestItems.DEBUG_ITEM.registerDebugMode(MOD_ID, (world, player, hand) -> {
            if (world.isClientSide()) {
                renderingBlit = !renderingBlit;
                color.set((float) Math.random(), (float) Math.random(), (float) Math.random(), 1.0f);
            }
        });
    }
}

