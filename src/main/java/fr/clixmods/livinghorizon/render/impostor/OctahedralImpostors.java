package fr.clixmods.livinghorizon.render.impostor;

//? if >=26.3 {
/*import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.resources.Identifier;
import java.util.Arrays;
import java.util.Optional;
*///?} elif >=1.21.5 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import java.util.Arrays;
//?} else {
/*import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.resources.Identifier;
import java.util.Arrays;
*///?}
//? if >=1.21.2 && <1.21.5 {
/*import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.ShaderProgram;
*///?} elif <1.21.2 {
/*import fr.clixmods.livinghorizon.platform.Events;
import net.minecraft.client.renderer.ShaderInstance;
*///?}
//? if >=26.2 && <26.3
//import net.minecraft.client.renderer.BindGroupLayouts;
//? if >=1.21.11 && <26.3
import net.minecraft.client.renderer.rendertype.RenderSetup;
//? if <1.21.11
//import net.minecraft.client.renderer.RenderStateShard;
import fr.clixmods.livinghorizon.FarConfig;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * Where the octahedral impostors are drawn (a kind in {@code Simplification.OCTAHEDRAL}): a render type of the
 * game's, with a shader of the mod's, a page (or its glow layer) as {@code Sampler0} and, whatever the variant, what is registered
 * under its normal map's name ({@link ImpostorAtlas#normalsId}) as {@code Sampler1}. Every octahedral sheet's
 * frames are trimmed ({@link TrimmedFrames}), and {@code Sampler1} says where each went: the page's normal map,
 * the rectangles in its alpha, or without one the table of the rectangles, a packed page's palette before them.
 *
 * <p>Each figure is one quad of four vertices that all carry the same thing: the figure's
 * middle, its yaw, its size and where its sheet is, and which corner each is. The vertex
 * shader ({@code octahedral_impostor.vsh}) turns the quad to the camera, finds where the camera
 * stands on the figure's hemi-octahedron and picks the three frames round it with their
 * weights; the fragment shader blends them, turns their normal maps into the world's and
 * lights them as the game lights a model, then the light where the figure stands and the fog,
 * as for any entity. The CPU works none of it out: it writes the same four vertices whichever
 * way the figure is seen. What the two shaders share is in {@code octahedral_impostor.glsl}.
 *
 * <p>From 1.21.6 the game has render pipelines and the uniform blocks the shaders read; 26.3's
 * shaders take their includes and locations another way ({@code octahedral_impostor_renderpearl}).
 * Before 1.21.6 the shaders read the game's plain uniforms ({@code octahedral_impostor_legacy}): a
 * pipeline in 1.21.5, a shader program the game makes when asked from 1.21.2, and before that a
 * shader the game makes with its own as resources load ({@link #register}). Never under a shader
 * pack, which would not know the shader: there the octahedral sheets are drawn a frame at a time,
 * the nearest ({@link ImpostorAtlas#octahedralShader()}), unless the shader draws them first into tiles of a
 * texture of the mod's own, which the pack draws as classic pictures ({@link LiveTiles}, {@link #liveType}).
 */
public final class OctahedralImpostors {
    /**
     * The options a variant of the shader is made with: {@code impostorOctaBlend}, {@code impostorOctaParallax},
     * the normal maps, and whether they are packed with the colours ({@link ImpostorAtlas#PACKED}).
     */
    static final int BLEND = 1, PARALLAX = 2, NORMALS = 4, PACKED = 8;
    /**
     * Added to the variant for the glow layer of a page ({@link ImpostorAtlas#glows}): the same frames
     * at the same places, at full light whatever the normals say, over the figure. A sheet with a glow
     * layer is never packed: its shader reads the depth and normals beside the glow's colours.
     */
    static final int GLOW = 16;

    /**
     * A variant drawn into a figure's tile of the live texture ({@link LiveTiles}) rather than on
     * screen: for a shader pack, which draws the tile as a classic picture.
     */
    static final int LIVE = 32;

    /**
     * A classic picture coming in or going out ({@code Dissolve}), alone or with {@link #GLOW}: drawn as
     * the game draws it, dithered as the octahedral ones are. Whole, the game's own shader draws it.
     */
    static final int CLASSIC = 64;

    /** Variants in all. */
    private static final int VARIANTS = 128;

    /** The render type of a page's classic pictures coming in or going out; never under a shader pack ({@link ImpostorAtlas#classicShader}). */
    static RenderType classicType(int page) {
        return typeOf(page, CLASSIC);
    }

    /** The same for the page's glow layer, drawn over its figures. */
    static RenderType classicGlowType(int page) {
        return typeOf(page, CLASSIC | GLOW);
    }

    /** The render type of a page's octahedral sheets, for the options set now and its layout: one per page and variant. */
    public static RenderType type(int page, int layout) {
        return typeOf(page, variant(layout));
    }

    /** The same for the page's glow layer, drawn over its figures. */
    public static RenderType glowType(int page, int layout) {
        return typeOf(page, variant(layout) | GLOW);
    }

    /** The colours a variant draws: the page, or its glow layer. */
    private static Identifier colours(int page, int variant) {
        return (variant & GLOW) != 0 ? ImpostorAtlas.glowId(page) : ImpostorAtlas.id(page);
    }

    /** What a variant reads beside the colours: a classic picture nothing, so the page again. */
    private static Identifier beside(int page, int variant) {
        return (variant & CLASSIC) != 0 ? ImpostorAtlas.id(page) : ImpostorAtlas.normalsId(page);
    }

    /**
     * The variant for the options set now and the layout of the page drawn: the normal maps are
     * there only if its sheets were baked with them, and the parallax reads the depth beside them.
     * Taken from the page, never from the options alone: a packed page read as plain colours showed
     * its palette places as red squares.
     */
    static int variant(int layout) {
        FarConfig config = FarConfig.get();
        boolean normals = layout != ImpostorAtlas.PLAIN;
        return (config.impostorOctaBlend ? BLEND : 0) | (normals && config.impostorOctaParallax ? PARALLAX : 0)
                | (normals ? NORMALS : 0) | (layout == ImpostorAtlas.PACKED ? PACKED : 0);
    }

    //? if >=26.3 {
    /*/^* Whether this game version can draw octahedral impostors. ^/
    public static final boolean SUPPORTED = true;

    /^* Whether the shader is there to draw them: always, the game makes it when asked. ^/
    public static boolean supported() {
        return SUPPORTED;
    }

    /^* Nothing to do before 1.21.2 only. ^/
    public static void register() {
    }

    // The entities' snippet: 26.4 builds their pipelines from variants and keeps none, so the
    // one 26.3 had is put together here, the same bind groups and states.
    //? if >=26.4 {
    /^private static final RenderPipeline.Snippet ENTITY = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.FOG)
            .withVertexShader("core/entity")
            .withFragmentShader("core/entity")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS)
            .withDepthStencilState(com.mojang.renderpearl.api.pipeline.DepthStencilState.DEFAULT)
            .withBindGroupLayout(BindGroupLayouts.LIGHTING)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
            .buildSnippet();
    ^///?} else
    private static final RenderPipeline.Snippet ENTITY = RenderPipelines.ENTITY_SNIPPET;

    /^* The pipeline of each variant, by {@link #variant}: made once, the first time it is drawn. ^/
    private static final RenderPipeline[] PIPELINES = new RenderPipeline[VARIANTS];

    private static RenderPipeline pipeline(int variant) {
        RenderPipeline made = PIPELINES[variant];
        if (made != null) return made;
        RenderPipeline.Builder builder = RenderPipeline.builder(ENTITY)
                .withLocation(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "pipeline/octahedral_impostor_" + variant))
                .withVertexShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor_renderpearl"))
                .withFragmentShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor_renderpearl"))
                .withCull(false)
                .withColorTargetState(ColorTargetState.DEFAULT);
        if ((variant & CLASSIC) != 0) builder.withShaderDefine("CLASSIC");
        if ((variant & GLOW) != 0) builder.withShaderDefine("GLOW");
        if ((variant & BLEND) != 0) builder.withShaderDefine("BLEND");
        if ((variant & PARALLAX) != 0) builder.withShaderDefine("PARALLAX");
        if ((variant & NORMALS) != 0) builder.withShaderDefine("NORMALS");
        if ((variant & PACKED) != 0) builder.withShaderDefine("PACKED");
        // Into a live tile, in a pass of colour alone: nothing tested against a depth, nothing blended.
        if ((variant & LIVE) != 0) builder.withShaderDefine("LIVE").withDepthStencilState(Optional.empty());
        // Sampler1 whatever the variant: the normal map, or the table of where the trimmed frames went.
        builder.withBindGroupLayout(BindGroupLayouts.SAMPLER1);
        return PIPELINES[variant] = builder.build();
    }

    private static RenderType[][] types = new RenderType[VARIANTS][16];

    private static RenderType typeOf(int page, int variant) {
        RenderType[] ofVariant = types[variant];
        if (page >= ofVariant.length) types[variant] = ofVariant = Arrays.copyOf(ofVariant, Math.max(page + 1, ofVariant.length * 2));
        RenderType type = ofVariant[page];
        if (type != null) return type;
        RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline(variant))
                .withTexture("Sampler0", colours(page, variant))
                .withTexture("Sampler1", beside(page, variant))
                .useLightmap();
        return ofVariant[page] = RenderType.create("livinghorizon_octahedral_impostor_" + variant + "_" + page, setup.createRenderSetup());
    }
    *///?} elif >=1.21.5 {
    /** Whether this game version can draw octahedral impostors. */
    public static final boolean SUPPORTED = true;

    /** Whether the shader is there to draw them: always, the game makes it when asked. */
    public static boolean supported() {
        return SUPPORTED;
    }

    /** Nothing to do before 1.21.2 only. */
    public static void register() {
    }

    /** The pipeline of each variant, by {@link #variant}: made once, the first time it is drawn. */
    private static final RenderPipeline[] PIPELINES = new RenderPipeline[VARIANTS];

    private static RenderPipeline pipeline(int variant) {
        RenderPipeline made = PIPELINES[variant];
        if (made != null) return made;
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "pipeline/octahedral_impostor_" + variant))
                .withCull(false);
        //? if >=1.21.6 {
        builder.withVertexShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor"))
                .withFragmentShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor"));
        if ((variant & CLASSIC) != 0) builder.withShaderDefine("CLASSIC");
        if ((variant & GLOW) != 0) builder.withShaderDefine("GLOW");
        if ((variant & BLEND) != 0) builder.withShaderDefine("BLEND");
        if ((variant & PARALLAX) != 0) builder.withShaderDefine("PARALLAX");
        if ((variant & PACKED) != 0) builder.withShaderDefine("PACKED");
        if ((variant & NORMALS) != 0) builder.withShaderDefine("NORMALS");
        if ((variant & LIVE) != 0) builder.withShaderDefine("LIVE");
        //?} else {
        /*// The game's plain uniforms in 1.21.5: the variant is one define, read as a number (LIVE too).
        builder.withVertexShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor_legacy"))
                .withFragmentShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor_legacy"))
                .withShaderDefine("VARIANT", variant)
                .withShaderDefine("CAMERA_RELATIVE");
        *///?}
        // Into a live tile, through a target of colour alone: nothing tested against a depth, nothing blended.
        if ((variant & LIVE) != 0) {
            //? if >=26.1 {
            /*builder.withDepthStencilState(java.util.Optional.empty());
            *///?} else
            builder.withDepthTestFunction(com.mojang.blaze3d.platform.DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false);
        }
        // Sampler1 whatever the variant: the normal map, or the table of where the trimmed frames went.
        //? if >=26.2 {
        /*builder.withBindGroupLayout(BindGroupLayouts.SAMPLER1);
        *///?} else
        builder.withSampler("Sampler1");
        return PIPELINES[variant] = builder.build();
    }

    private static RenderType[][] types = new RenderType[VARIANTS][16];

    /**
     * Where the live tiles are drawn ({@link LiveTiles}): a target of colour alone round the live texture,
     * which the backend hands out while it draws them. A render type opens a pass of its own on its output.
     */
    //? if >=1.21.11 {
    private static final net.minecraft.client.renderer.rendertype.OutputTarget LIVE_OUTPUT =
            new net.minecraft.client.renderer.rendertype.OutputTarget("livinghorizon_live_tiles", LiveTiles::target);
    //?} else {
    /*private static final RenderStateShard.OutputStateShard LIVE_OUTPUT =
            new RenderStateShard.OutputStateShard("livinghorizon_live_tiles", LiveTiles::target);
    *///?}

    private static RenderType typeOf(int page, int variant) {
        RenderType[] ofVariant = types[variant];
        if (page >= ofVariant.length) types[variant] = ofVariant = Arrays.copyOf(ofVariant, Math.max(page + 1, ofVariant.length * 2));
        RenderType type = ofVariant[page];
        if (type != null) return type;
        String name = "livinghorizon_octahedral_impostor_" + variant + "_" + page;
        //? if >=1.21.11 {
        RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline(variant))
                .withTexture("Sampler0", colours(page, variant))
                .withTexture("Sampler1", beside(page, variant))
                .useLightmap();
        if ((variant & LIVE) != 0) setup.setOutputTarget(LIVE_OUTPUT);
        return ofVariant[page] = RenderType.create(name, setup.createRenderSetup());
        //?} else {
        /*RenderType.CompositeState.CompositeStateBuilder state = RenderType.CompositeState.builder()
                .setTextureState(textures(page, variant))
                .setLightmapState(RenderStateShard.LIGHTMAP);
        if ((variant & LIVE) != 0) state.setOutputState(LIVE_OUTPUT);
        return ofVariant[page] = RenderType.create(name, 1536, pipeline(variant), state.createCompositeState(false));
        *///?}
    }
    //?} elif >=1.21.2 {
    /*/^* Whether this game version can draw octahedral impostors. ^/
    public static final boolean SUPPORTED = true;

    /^* Whether the shader is there to draw them: always, the game makes it when asked. ^/
    public static boolean supported() {
        return SUPPORTED;
    }

    /^* Nothing to do before 1.21.2 only. ^/
    public static void register() {
    }

    /^* The shader program of each variant, by {@link #variant}: the game makes it the first time it is drawn. ^/
    private static final ShaderProgram[] PROGRAMS = new ShaderProgram[VARIANTS];

    private static ShaderProgram program(int variant) {
        ShaderProgram program = PROGRAMS[variant];
        if (program == null) {
            // The game's plain uniforms in these versions: the variant is one define, read as a number (LIVE too).
            ShaderDefines defines = ShaderDefines.builder().define("VARIANT", String.valueOf(variant)).define("CAMERA_RELATIVE").build();
            PROGRAMS[variant] = program = new ShaderProgram(
                    Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor_program"),
                    DefaultVertexFormat.NEW_ENTITY, defines);
        }
        return program;
    }

    private static RenderType[][] types = new RenderType[VARIANTS][16];

    private static RenderType typeOf(int page, int variant) {
        RenderType[] ofVariant = types[variant];
        if (page >= ofVariant.length) types[variant] = ofVariant = Arrays.copyOf(ofVariant, Math.max(page + 1, ofVariant.length * 2));
        RenderType type = ofVariant[page];
        if (type != null) return type;
        // The game draws nothing with a program that did not compile, and says nothing: a live tile would
        // stay empty, its figure gone under the pack. Asked here, it throws instead, and the live tiles
        // give way to the nearest frame (LiveTiles.render). The live variant draws into the live texture's
        // target, standing in for the main one (GlBake.drawLive), which has no depth to test against.
        if ((variant & LIVE) != 0 && net.minecraft.client.Minecraft.getInstance().getShaderManager().getProgram(program(variant)) == null) {
            throw new IllegalStateException("the octahedral shader's live variant " + variant + " did not compile");
        }
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(new RenderStateShard.ShaderStateShard(program(variant)))
                .setTextureState(textures(page, variant))
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .setCullState(RenderStateShard.NO_CULL)
                .createCompositeState(false);
        return ofVariant[page] = RenderType.create("livinghorizon_octahedral_impostor_" + variant + "_" + page,
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, state);
    }
    *///?} else {
    /*/^* Whether this game version can draw octahedral impostors. ^/
    public static final boolean SUPPORTED = true;

    /^* The shader, made by the game with its own as resources load; null until then, or if it failed. ^/
    private static ShaderInstance shader;

    /^* Asks the game to make the shader with its own as resources load: it makes none it was not told of. ^/
    public static void register() {
        Events.shader("octahedral_impostor_legacy", DefaultVertexFormat.NEW_ENTITY, made -> shader = made);
    }

    /^* Whether the shader is there to draw them: made as resources loaded. ^/
    public static boolean supported() {
        return shader != null;
    }

    private static RenderType[][] types = new RenderType[VARIANTS][16];

    private static RenderType typeOf(int page, int variant) {
        RenderType[] ofVariant = types[variant];
        if (page >= ofVariant.length) types[variant] = ofVariant = Arrays.copyOf(ofVariant, Math.max(page + 1, ofVariant.length * 2));
        RenderType type = ofVariant[page];
        if (type != null) return type;
        // One shader for every variant, the game's shaders of these versions taking no defines: the
        // variant is a uniform, set as the render type's state is set up, just before it draws.
        RenderStateShard.TexturingStateShard setVariant = new RenderStateShard.TexturingStateShard(
                "livinghorizon_octahedral_variant_" + variant, () -> {
                    if (shader != null) shader.safeGetUniform("Variant").set(variant);
                }, () -> { });
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                .setTextureState(textures(page, variant))
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .setCullState(RenderStateShard.NO_CULL)
                .setTexturingState(setVariant)
                .createCompositeState(false);
        return ofVariant[page] = RenderType.create("livinghorizon_octahedral_impostor_" + variant + "_" + page,
                DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, state);
    }
    *///?}

    /**
     * The render type that draws a page's octahedral sheets into the figures' tiles of the live
     * texture ({@link LiveTiles}), for the options set now; only where the live tiles are drawn.
     */
    static RenderType liveType(int page, int layout) {
        return typeOf(page, variant(layout) | LIVE);
    }

    // The page (its glow layer for GLOW) as Sampler0 and, whatever the variant, what is registered under
    // its normal map's name as Sampler1 (the normal map, or the table of where the trimmed frames went),
    // in the order they are added; the lightmap is Sampler2. CLASSIC: without mipmaps, as the game sets the page
    // to draw it whole, or the picture would jump as it gets there.
    //? if >=1.21.6 && <1.21.11 {
    /*private static RenderStateShard.MultiTextureStateShard textures(int page, int variant) {
        return RenderStateShard.MultiTextureStateShard.builder()
                .add(colours(page, variant), (variant & CLASSIC) == 0)
                .add(beside(page, variant), (variant & CLASSIC) == 0)
                .build();
    }
    *///?} elif <1.21.6 {
    /*private static RenderStateShard.MultiTextureStateShard textures(int page, int variant) {
        return new RenderStateShard.MultiTextureStateShard.Builder()
                .add(colours(page, variant), false, (variant & CLASSIC) == 0)
                .add(beside(page, variant), false, (variant & CLASSIC) == 0)
                .build();
    }
    *///?}

    private OctahedralImpostors() {
    }
}
