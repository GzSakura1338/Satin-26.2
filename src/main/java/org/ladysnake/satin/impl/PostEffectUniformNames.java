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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The uniform names a post effect's json declares, recovered by reading the file ourselves.
 *
 * <p>Minecraft parses {@code "uniforms"} into {@code Map<String, List<UniformValue>>} - block name to
 * values - and throws the per-uniform {@code "name"} away, because the std140 layout is positional
 * and vanilla shaders never need to address a member by name. Satin's whole API is name-addressed,
 * so it re-reads the json and rebuilds the mapping, relying on the fact that both parses walk the
 * same array in the same order.
 */
public final class PostEffectUniformNames {
    /** For each pass, in order: block name to the names of that block's members, in declaration order. */
    private final List<Map<String, List<String>>> passes;

    private PostEffectUniformNames(List<Map<String, List<String>>> passes) {
        this.passes = passes;
    }

    /**
     * @param passIndex which pass of the effect, matching {@code passes[i]} in the json
     * @param blockName the std140 block
     * @return the block's member names in declaration order, or an empty list if the pass declares no such block
     */
    public List<String> getMemberNames(int passIndex, String blockName) {
        if (passIndex < 0 || passIndex >= this.passes.size()) {
            return List.of();
        }
        return this.passes.get(passIndex).getOrDefault(blockName, List.of());
    }

    /**
     * Reads the uniform declarations out of a post effect definition.
     *
     * @param location the effect's id, e.g. {@code mymod:my_effect} for {@code assets/mymod/post_effect/my_effect.json}
     */
    public static PostEffectUniformNames load(ResourceProvider resources, Identifier location) throws IOException {
        Identifier file = location.withPath(path -> "post_effect/" + path + ".json");
        Optional<Resource> resource = resources.getResource(file);
        if (resource.isEmpty()) {
            throw new IOException("Missing post effect definition " + file);
        }

        List<Map<String, List<String>>> passes = new ArrayList<>();
        try (Reader reader = resource.get().openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonElement passList = root.get("passes");
            if (passList != null && passList.isJsonArray()) {
                for (JsonElement pass : passList.getAsJsonArray()) {
                    passes.add(readPass(pass));
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Malformed post effect definition " + file, e);
        }

        return new PostEffectUniformNames(passes);
    }

    private static Map<String, List<String>> readPass(JsonElement pass) {
        if (!pass.isJsonObject()) {
            return Map.of();
        }
        JsonElement uniforms = pass.getAsJsonObject().get("uniforms");
        if (uniforms == null || !uniforms.isJsonObject()) {
            return Map.of();
        }

        Map<String, List<String>> blocks = new HashMap<>();
        for (Map.Entry<String, JsonElement> block : uniforms.getAsJsonObject().entrySet()) {
            if (!block.getValue().isJsonArray()) {
                continue;
            }
            JsonArray members = block.getValue().getAsJsonArray();
            List<String> names = new ArrayList<>(members.size());
            for (JsonElement member : members) {
                // A member with no name can never be addressed, but it still occupies a std140 slot,
                // so it has to keep its place in the list.
                names.add(member.isJsonObject() && member.getAsJsonObject().has("name")
                        ? member.getAsJsonObject().get("name").getAsString()
                        : "");
            }
            blocks.put(block.getKey(), names);
        }
        return blocks;
    }
}
