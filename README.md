# Satin

A lightweight Fabric library for shader usage.

> ### About this fork
>
> This is an **unofficial fork** of [Ladysnake/Satin](https://github.com/Ladysnake/Satin), updated to run on
> **Minecraft 26.2** ("Chaos Cubed"). Satin is the work of Ladysnake (Pyrofab et al.) and is licensed under the
> **LGPL-3.0-or-later**; this fork keeps that license, and all original copyright notices are intact.
>
> Upstream's last release targets 1.21.4. Minecraft rewrote its renderer in 1.21.5 — `ShaderProgram`,
> `GlUniform`, `RenderPhase` and the old post-processing chain format were all removed — and Satin was
> built directly on those. This fork carries out that migration and then forward-ports it through the
> 26.x line. The API therefore differs from upstream in the places where the underlying concept no
> longer exists; **see [`changelog.md`](changelog.md) for the full list of breaking changes.**
>
> **Minecraft 26.x is a different beast from the 1.21.x line:**
> - **Requires Java 25** (was 21). Build and run with a JDK 25.
> - **The game ships unobfuscated** — official Mojang names are baked into the jar, so there are no
>   Yarn or proguard mappings. This fork is written against those official names (loom's non-remap
>   `net.fabricmc.fabric-loom` plugin, no `mappings` dependency). 1.21.11 was the last obfuscated version.
> - **Vulkan-ready:** 26.2 adds an experimental Vulkan renderer beside OpenGL. Satin drives the GPU
>   exclusively through Mojang's `RenderPipeline`/`GpuDevice` abstraction (no raw GL calls), so it works
>   under both the OpenGL and "Prefer Vulkan" backends.
>
> This fork is not affiliated with or endorsed by Ladysnake. For upstream Satin, use the original repository.

---

## Adding Satin to your project

**This fork is not published to any maven repository.** Ladysnake's maven only carries upstream Satin, which
stops at 1.21.4 — pulling `org.ladysnake:satin` from there will not get you this version. Build it yourself:

```sh
./gradlew build              # jar lands in build/libs/
./gradlew publishToMavenLocal
```

Then, in the consuming mod's `build.gradle`:

```gradle
repositories {
    mavenLocal()
}

dependencies {
    modImplementation "org.ladysnake:satin:4.0.0"
    // Include Satin as a Jar-in-Jar dependency (optional)
    include "org.ladysnake:satin:4.0.0"
}
```

*If you wish your mod to be 100% standalone, you also need to include the `fabric-api-base` and `fabric-resource-loader-v0` modules from Fabric API in your mod jar.*

## Using Satin

### Changes to Vanilla

Simply having Satin installed alters the game in a few ways, mainly related to post effects.

- **Writable uniform buffers**: Minecraft uploads a post effect's uniform block once, at load, and never
  writes to it again — so it asks the GPU for a read-only buffer. Satin marks those buffers as copy
  destinations, which is what lets a uniform be changed at runtime at all.
- **Readable depth**: every `Framebuffer` implements `ReadableDepthFramebuffer`, which keeps a copy of the
  depth buffer taken once the world has finished drawing. A shader cannot sample the depth texture it is
  also writing to, so an effect that reads scene depth needs this copy.

Satin **does not** set the post effect in `GameRenderer`, except if a mod registers a `PickEntityShaderCallback`.

Two features from earlier versions are gone, because the concepts they were built on no longer exist:
custom **block** render layers (block layers are now a fixed enum baked into chunk meshing), and the
`satin:format` key for custom target formats (targets are codec-parsed and frame-graph allocated now).
Custom framebuffer formats are still available programmatically via `CustomFormatFramebuffers.create`.

### Shader Management

Satin's main feature is the Shader Effect management facility. 

`ShaderEffect` is a Minecraft class implementing data driven post processing shaders, with a few caveats.
First, those shader effects are initialized immediately at construction, but they must be initialized after the game has
finished loading to avoid gl errors. Then, they must be updated each time the game's resolution changes.
Finally, they do not have any way of setting uniforms from external code.

Satin can manage a shader effect for you, giving you a `ManagedShaderEffect` object.
This shader effect is lazily initialized - although it can be initialized manually at any time.
Initialized shader effects will be automatically reloaded each time the game's resolution changes,
and during resource reloading. It also provides a number of access methods to set uniforms dynamically.

Here is the whole java code for a mod that applies a basic shader to the game:

```java
public class GreyscaleMinecraft implements ClientModInitializer {
    // loads assets/shaderexample/post_effect/greyscale.json
    private static final ManagedShaderEffect GREYSCALE_SHADER = ShaderEffectManager.getInstance()
    		.manage(Identifier.of("shaderexample", "greyscale"));
    private static boolean enabled = true;  // can be disabled whenever you want
    
    @Override
    public void onInitializeClient() {
        // the render method of the shader will be called after the game
        // has drawn the world on the main framebuffer, when it renders
        // vanilla post process shaders
    	ShaderEffectRenderCallback.EVENT.register(tickDelta -> {
    	    if (enabled) {
                GREYSCALE_SHADER.render(tickDelta);
            }
    	});
    }
}
```

A post effect is defined by `assets/<namespace>/post_effect/<name>.json`, with its fragment shaders in
`assets/<namespace>/shaders/post/`. For examples, look for the `assets/minecraft/post_effect` folder in the
minecraft source (description of those shaders can be found on the [Minecraft Wiki](https://minecraft.wiki/w/Shaders)),
or at Satin's own [test mod](src/testmod/resources/assets).

Uniforms live in named `layout(std140)` blocks; Satin addresses them by the `name` you give each member
in the json, so `findUniform1f("STime")` keeps working as it always has.

There is also a real application of this library in [Requiem](https://github.com/Ladysnake/Requiem/blob/d95c4f5c55/src/main/java/ladysnake/requiem/client/RequiemFx.java)
(written against Satin 1.x, so its shader paths and uniform declarations predate the 1.21.5 rewrite - see `changelog.md`).

### RenderLayer Utilities

The `ManagedFramebuffer` and `ManagedCoreShader` classes have methods to obtain clones of existing `RenderLayer` objects.
The clone draws into the `ManagedFramebuffer` for the former, or with the custom render pipeline for the latter. This can
be notably used to render custom effects on entities and block entities.

For examples of entities using those, see [the relevant test mod](https://github.com/Ladysnake/Satin/blob/master/test_mods/render-layer/src/main/java/ladysnake/satinrenderlayer/).

**Regular blocks do not support custom render layers.** For advanced shader materials, you should consider using
an alternative renderer like [Canvas](https://github.com/grondag/canvas).

### Shader Utilities

Satin has a few utility classes and methods to facilitate working with shaders, not limited to `ShaderEffect`. 
`ShaderLoader` provides a way to load, create and link OpenGL shader programs through a single method call, 
`GlPrograms` offer helper methods that operate on those programs, and the `matrix` package helps with matrix retrieval and manipulation. 
More information is available in the javadoc.

### Events

Satin adds in a few events for rendering purposes / related to shaders. Currently, there are 5 available callbacks:

- `EntitiesPostRenderCallback`: fired between entity rendering end and block entity rendering start
- `PickEntityShaderCallback`: allows mods to add their own entity view shaders
- `PostWorldRenderCallback`: allows mods to render things between the moment minecraft finishes rendering the world
and the moment it starts rendering HUD's and GUI's
- `ResolutionChangeCallback`: allows mods to react to resolution changes
- `ShaderEffectRenderCallback`: fired at the time vanilla renders their post process shaders

*Note that those events may move to a more dedicated library at some point.*

## Full documentation

This [repository's wiki](https://github.com/Ladysnake/Satin/wiki) provides documentation to write and use shaders with Satin API.
