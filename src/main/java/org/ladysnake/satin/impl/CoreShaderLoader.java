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
import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.BindGroupLayout;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.renderer.BindGroupLayouts;
import com.mojang.blaze3d.shaders.UniformType;
import net.minecraft.client.renderer.UniformValue;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;

import java.io.IOException;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Builds a {@link RenderPipeline} out of a Satin core shader definition.
 *
 * <p>Minecraft used to load core shaders from json itself; since 1.21.5 pipelines are declared in
 * code and there is no json format left to lean on. Satin keeps one, both so that mods carry on
 * shipping shaders as assets and so a shader can still be swapped out on a resource reload.
 *
 * <p>The definition lives at {@code assets/<namespace>/shaders/core/<name>.json}:
 * <pre>{@code
 * {
 *   "vertex": "mymod:core/my_shader",     // -> shaders/core/my_shader.vsh
 *   "fragment": "mymod:core/my_shader",   // -> shaders/core/my_shader.fsh
 *   "samplers": [ { "name": "Sampler0" } ],
 *   "uniforms": {
 *     "SatinUniforms": [ { "name": "STime", "type": "float", "value": 0.0 } ]
 *   },
 *   "blend": { "src_color": "SRC_ALPHA", "dst_color": "ONE_MINUS_SRC_ALPHA" },
 *   "cull": true,
 *   "depth_test": "LEQUAL",
 *   "depth_write": true
 * }
 * }</pre>
 *
 * <p>Every uniform lives in a named std140 block, matching how post effects declare theirs, and the
 * shader source must declare the block with the same name and member order.
 */
public final class CoreShaderLoader {
    private CoreShaderLoader() {
    }

    public static CoreShaderProgram load(ResourceProvider resources, Identifier location, VertexFormat vertexFormat, PrimitiveTopology drawMode) throws IOException {
        Identifier file = location.withPath(path -> "shaders/core/" + path + ".json");
        Optional<Resource> resource = resources.getResource(file);
        if (resource.isEmpty()) {
            throw new IOException("Missing core shader definition " + file);
        }

        JsonObject root;
        try (Reader reader = resource.get().openAsReader()) {
            root = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (RuntimeException e) {
            throw new IOException("Malformed core shader definition " + file, e);
        }

        // Everything an entity shader is normally handed: DynamicTransforms, Projection, Fog, Lighting.
        RenderPipeline.Builder builder = RenderPipeline.builder()
                .withLocation(location)
                .withVertexShader(readShaderId(root, "vertex", location, file))
                .withFragmentShader(readShaderId(root, "fragment", location, file))
                .withVertexBinding(0, vertexFormat)
                .withPrimitiveTopology(drawMode)
                .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                .withBindGroupLayout(BindGroupLayouts.FOG)
                .withBindGroupLayout(BindGroupLayouts.LIGHTING);

        // The shader's own samplers and std140 uniform blocks share a single bind group layout;
        // std140 lays members out in declaration order, so keep the json order intact here too.
        Map<String, List<NamedUniform>> declarations = readUniforms(root, file);
        BindGroupLayout.Builder layout = BindGroupLayout.builder();
        for (String sampler : readSamplers(root)) {
            layout.withSampler(sampler);
        }
        for (String blockName : declarations.keySet()) {
            layout.withUniform(blockName, UniformType.UNIFORM_BUFFER);
        }
        builder.withBindGroupLayout(layout.build());

        applyRenderState(root, builder, file);

        RenderPipeline pipeline = builder.build();

        Map<String, GpuBuffer> buffers = new HashMap<>();
        List<UniformBlock> blocks = new ArrayList<>();
        for (Map.Entry<String, List<NamedUniform>> block : declarations.entrySet()) {
            List<String> names = block.getValue().stream().map(NamedUniform::name).toList();
            List<UniformValue> values = block.getValue().stream().map(NamedUniform::value).toList();

            GpuBuffer buffer = createBuffer(location + " / " + block.getKey(), values);
            buffers.put(block.getKey(), buffer);
            blocks.add(new UniformBlock(block.getKey(), names, values, buffer));
        }

        return new CoreShaderProgram(pipeline, blocks, buffers);
    }

    /**
     * Allocates the block's buffer, seeded with the values from json.
     *
     * <p>{@code USAGE_COPY_DST} is what makes the buffer writable after creation - without it the
     * backend rejects every subsequent uniform update.
     */
    private static GpuBuffer createBuffer(String label, List<UniformValue> values) {
        Std140SizeCalculator size = new Std140SizeCalculator();
        for (UniformValue value : values) {
            value.addSize(size);
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder writer = Std140Builder.onStack(stack, size.get());
            for (UniformValue value : values) {
                value.writeTo(writer);
            }
            ByteBuffer data = writer.get();
            return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, data);
        }
    }

    private static Identifier readShaderId(JsonObject root, String key, Identifier location, Identifier file) throws IOException {
        JsonElement value = root.get(key);
        if (value == null) {
            // Default to a source file named after the shader itself, which is what most shaders want.
            return location.withPath(path -> "core/" + path);
        }
        Identifier id = Identifier.tryParse(value.getAsString());
        if (id == null) {
            throw new IOException("Invalid " + key + " shader id '" + value.getAsString() + "' in " + file);
        }
        return id;
    }

    private static List<String> readSamplers(JsonObject root) {
        JsonElement samplers = root.get("samplers");
        if (samplers == null || !samplers.isJsonArray()) {
            return List.of();
        }

        List<String> names = new ArrayList<>();
        for (JsonElement sampler : samplers.getAsJsonArray()) {
            if (sampler.isJsonObject() && sampler.getAsJsonObject().has("name")) {
                names.add(sampler.getAsJsonObject().get("name").getAsString());
            } else if (sampler.isJsonPrimitive()) {
                names.add(sampler.getAsString());
            }
        }
        return names;
    }

    /**
     * Reads the uniform blocks, keeping declaration order: std140 lays members out in the order they
     * are written, so a map that reorders them would corrupt every value in the block.
     */
    private static Map<String, List<NamedUniform>> readUniforms(JsonObject root, Identifier file) throws IOException {
        JsonElement uniforms = root.get("uniforms");
        if (uniforms == null || !uniforms.isJsonObject()) {
            return Map.of();
        }

        Map<String, List<NamedUniform>> blocks = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> block : uniforms.getAsJsonObject().entrySet()) {
            if (!block.getValue().isJsonArray()) {
                throw new IOException("Uniform block " + block.getKey() + " in " + file + " must be an array of uniforms");
            }

            JsonArray members = block.getValue().getAsJsonArray();
            List<NamedUniform> parsed = new ArrayList<>(members.size());
            for (JsonElement member : members) {
                if (!member.isJsonObject()) {
                    throw new IOException("Uniform in block " + block.getKey() + " of " + file + " must be an object");
                }
                JsonObject uniform = member.getAsJsonObject();
                if (!uniform.has("name")) {
                    throw new IOException("Uniform in block " + block.getKey() + " of " + file + " is missing a name");
                }
                String name = uniform.get("name").getAsString();
                UniformValue value = UniformValue.CODEC.parse(JsonOps.INSTANCE, uniform)
                        .getOrThrow(error -> new IllegalArgumentException("Invalid uniform " + name + " in " + file + ": " + error));
                parsed.add(new NamedUniform(name, value));
            }
            blocks.put(block.getKey(), parsed);
        }
        return blocks;
    }

    private static void applyRenderState(JsonObject root, RenderPipeline.Builder builder, Identifier file) throws IOException {
        if (root.has("cull")) {
            builder.withCull(root.get("cull").getAsBoolean());
        }
        // Depth test and depth write are a single state object now, so gather both before building it.
        if (root.has("depth_test") || root.has("depth_write")) {
            CompareOp depthTest = root.has("depth_test")
                    ? parseDepthTest(root.get("depth_test").getAsString(), file)
                    : CompareOp.LESS_THAN_OR_EQUAL;
            boolean depthWrite = !root.has("depth_write") || root.get("depth_write").getAsBoolean();
            builder.withDepthStencilState(new DepthStencilState(depthTest, depthWrite));
        }
        if (root.has("blend")) {
            builder.withColorTargetState(new ColorTargetState(parseBlend(root.getAsJsonObject("blend"), file)));
        }
    }

    private static BlendFunction parseBlend(JsonObject blend, Identifier file) throws IOException {
        // Named presets cover what a shader json realistically wants; spelling out the four factors
        // is possible but noisy, and every vanilla pipeline uses a preset.
        String preset = blend.has("preset") ? blend.get("preset").getAsString() : "TRANSLUCENT";
        return switch (preset.toUpperCase(java.util.Locale.ROOT)) {
            case "TRANSLUCENT" -> BlendFunction.TRANSLUCENT;
            case "TRANSLUCENT_PREMULTIPLIED_ALPHA" -> BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA;
            case "ADDITIVE" -> BlendFunction.ADDITIVE;
            case "LIGHTNING" -> BlendFunction.LIGHTNING;
            case "GLINT" -> BlendFunction.GLINT;
            case "OVERLAY" -> BlendFunction.OVERLAY;
            case "INVERT" -> BlendFunction.INVERT;
            case "ENTITY_OUTLINE_BLIT" -> BlendFunction.ENTITY_OUTLINE_BLIT;
            default -> throw new IOException("Unknown blend preset '" + preset + "' in " + file);
        };
    }

    private static CompareOp parseDepthTest(String name, Identifier file) throws IOException {
        // The json uses the classic short GLSL-style names; map them onto the comparison operators.
        return switch (name.toUpperCase(java.util.Locale.ROOT)) {
            case "NO", "ALWAYS" -> CompareOp.ALWAYS_PASS;
            case "EQUAL" -> CompareOp.EQUAL;
            case "LEQUAL" -> CompareOp.LESS_THAN_OR_EQUAL;
            case "LESS" -> CompareOp.LESS_THAN;
            case "GREATER" -> CompareOp.GREATER_THAN;
            default -> throw new IOException("Unknown depth_test '" + name + "' in " + file
                    + ". Expected one of: no, equal, lequal, less, greater");
        };
    }

    private record NamedUniform(String name, UniformValue value) {
    }
}
