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
package org.ladysnake.satintestcore.item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import org.ladysnake.satintestcore.SatinTestCore;
import org.ladysnake.satintestcore.block.SatinTestBlocks;

public class SatinTestItems {
    private static final ResourceKey<Item> DEBUG_ITEM_KEY =
            ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(SatinTestCore.MOD_ID, "debug_item"));
    private static final ResourceKey<Item> DEBUG_BLOCK_ITEM_KEY =
            ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(SatinTestCore.MOD_ID, "debug_block"));

    // Like blocks, an item has to carry its own id in its settings before it can be registered.
    public static final DebugItem DEBUG_ITEM = new DebugItem(new Item.Properties().setId(DEBUG_ITEM_KEY));
    public static final BlockItem DEBUG_BLOCK =
            new BlockItem(SatinTestBlocks.DEBUG_BLOCK, new Item.Properties().setId(DEBUG_BLOCK_ITEM_KEY));

    public static void init() {
        Registry.register(BuiltInRegistries.ITEM, DEBUG_ITEM_KEY, DEBUG_ITEM);
        Registry.register(BuiltInRegistries.ITEM, DEBUG_BLOCK_ITEM_KEY, DEBUG_BLOCK);
    }
}