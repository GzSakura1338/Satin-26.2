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
package org.ladysnake.satintestcore;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.ladysnake.satinbasictest.SatinBasicTest;

/**
 * Drives every Satin subsystem through an actual frame, in an actual world.
 *
 * <p>Loading a shader only parses its json - the GLSL is not compiled, no uniform is ever uploaded and
 * no framebuffer allocated until something draws. So a shader can "load" perfectly and still be
 * broken. This gets the game to draw one, which is the only thing that proves any of it works.
 */
public class SatinClientGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            singleplayer.getClientLevel().waitForChunksRender();
            context.takeScreenshot("satin_world_loaded");

            // Post effect chain: compiles the fragment shader, uploads a std140 block through a buffer
            // Satin had to make writable, and runs the whole thing through the frame graph.
            //
            // The tint is set from code, over a json default of plain white, so the screenshot only
            // comes out green if the uniform actually reached the GPU. A blit that silently dropped
            // the uniform would look exactly like the unmodified world.
            context.runOnClient(client -> {
                SatinBasicTest.setColorModulate(0.2f, 1.0f, 0.2f, 1.0f);
                SatinBasicTest.renderingBlit = true;
            });
            context.waitTicks(20);
            context.takeScreenshot("satin_post_effect");
            context.runOnClient(client -> SatinBasicTest.renderingBlit = false);

            // Custom core shader (the wither, drawn with Satin's own render pipeline) and a post
            // effect's own framebuffer as a render target (the golem, drawn into it rather than the
            // screen). Both go through RenderSetup-derived render layers.
            singleplayer.getServer().runCommand("summon satinrenderlayer:rainbow_wither ~ ~ ~3");
            singleplayer.getServer().runCommand("summon satinrenderlayer:illusion_golem ~3 ~ ~3");
            context.waitTicks(40);
            context.takeScreenshot("satin_render_layers");
        }
    }
}
