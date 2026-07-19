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
package org.ladysnake.satinrenderlayer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;
import org.ladysnake.satin.api.event.EntitiesPreRenderCallback;
import org.ladysnake.satin.api.event.ShaderEffectRenderCallback;
import org.ladysnake.satin.api.managed.ManagedCoreShader;
import org.ladysnake.satin.api.managed.ManagedFramebuffer;
import org.ladysnake.satin.api.managed.ManagedShaderEffect;
import org.ladysnake.satin.api.managed.ShaderEffectManager;
import org.ladysnake.satin.api.managed.uniform.Uniform1f;

/**
 * Exercises the two ways Satin changes how something is drawn: sending it to a post effect's own
 * framebuffer (the golem), and drawing it with a custom core shader (the wither).
 */
public final class SatinRenderLayerTest {
    private static final String MOD_ID = "satinrenderlayer";

    /* * * * ManagedShaderEffect-based RenderType entity rendering * * * */

    private static final ResourceKey<EntityType<?>> ILLUSION_GOLEM_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "illusion_golem"));

    public static final @NotNull EntityType<IronGolem> ILLUSION_GOLEM =
            Registry.register(
                    BuiltInRegistries.ENTITY_TYPE,
                    ILLUSION_GOLEM_KEY,
                    EntityType.Builder.of(IronGolem::new, MobCategory.CREATURE)
                            .sized(EntityTypes.IRON_GOLEM.getWidth(), EntityTypes.IRON_GOLEM.getHeight())
                            .build(ILLUSION_GOLEM_KEY)
            );

    public static final ManagedShaderEffect illusionEffect = ShaderEffectManager.getInstance()
            .manage(Identifier.fromNamespaceAndPath(MOD_ID, "illusion"),
                    effect -> effect.setUniformValue("ColorModulate", 1.2f, 0.7f, 0.2f, 1.0f));

    /** Declared {@code "persistent": true} in the json, which is what makes it addressable from code. */
    public static final ManagedFramebuffer illusionBuffer = illusionEffect.getTarget("final");

    /* * * * ManagedCoreShader-based RenderType entity rendering * * * */

    private static final ResourceKey<EntityType<?>> RAINBOW_WITHER_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "rainbow_wither"));

    public static final @NotNull EntityType<WitherBoss> RAINBOW_WITHER =
            Registry.register(
                    BuiltInRegistries.ENTITY_TYPE,
                    RAINBOW_WITHER_KEY,
                    EntityType.Builder.of((EntityType<WitherBoss> entityType, Level world) -> {
                                WitherBoss witherEntity = new WitherBoss(entityType, world);
                                witherEntity.setNoAi(true);
                                return witherEntity;
                            }, MobCategory.CREATURE)
                            .sized(EntityTypes.WITHER.getWidth(), EntityTypes.WITHER.getHeight())
                            .build(RAINBOW_WITHER_KEY)
            );

    public static final ManagedCoreShader rainbow = ShaderEffectManager.getInstance()
            .manageCoreShader(Identifier.fromNamespaceAndPath(MOD_ID, "rainbow"));

    private static final Uniform1f uniformSTime = rainbow.findUniform1f("STime");

    /**
     * When set, every living entity is drawn with {@link #rainbow} instead of its usual shader.
     *
     * @see org.ladysnake.satintestcore.mixin.LivingEntityRendererMixin
     */
    public static boolean shadeAllEntities = true;

    private static int ticks;

    public static void onInitializeClient() {
        FabricDefaultAttributeRegistry.register(ILLUSION_GOLEM, IronGolem.createAttributes());
        FabricDefaultAttributeRegistry.register(RAINBOW_WITHER, WitherBoss.createAttributes());
        EntityRendererRegistry.register(ILLUSION_GOLEM, IllusionGolemEntityRenderer::new);
        EntityRendererRegistry.register(RAINBOW_WITHER, RainbowWitherEntityRenderer::new);

        // G toggles the shader off, so you can compare against vanilla rendering while walking around.
        KeyMapping toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.satinrenderlayer.toggle_shader", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ticks++;
            while (toggle.consumeClick()) {
                shadeAllEntities = !shadeAllEntities;
                if (client.player != null) {
                    client.player.sendOverlayMessage(
                            Component.literal("Satin: entity shader " + (shadeAllEntities ? "ON" : "OFF")));
                }
            }
        });

        EntitiesPreRenderCallback.EVENT.register((camera, frustum, tickDelta) -> uniformSTime.set((ticks + tickDelta) * 0.05f));

        ShaderEffectRenderCallback.EVENT.register(tickDelta -> {
            // The golem was drawn into `final` rather than the screen. Run the effect over it - the
            // chain ends back in `final` - then composite the result over the scene and wipe it, so
            // the next frame does not start with this one's golem still in it.
            illusionEffect.render(tickDelta);
            illusionBuffer.draw();
            illusionBuffer.clear();
        });
    }

    private SatinRenderLayerTest() {
    }
}
