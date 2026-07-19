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
package org.ladysnake.satintestcore.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import org.ladysnake.satintestcore.SatinTestCore;

public class SatinTestBlocks {
    private static final ResourceKey<Block> DEBUG_BLOCK_KEY =
            ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(SatinTestCore.MOD_ID, "debug_block"));

    // A block has to know its own id before it is registered, so the key goes into its settings.
    public static final Block DEBUG_BLOCK =
            new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).setId(DEBUG_BLOCK_KEY));

    public static void init() {
        Registry.register(BuiltInRegistries.BLOCK, DEBUG_BLOCK_KEY, DEBUG_BLOCK);
    }
}
