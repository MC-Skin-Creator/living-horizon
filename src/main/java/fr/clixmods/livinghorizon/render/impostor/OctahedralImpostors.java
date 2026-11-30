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
*///?} elif >=1.21.6 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import java.util.Arrays;
//?}
//? if >=26.2 && <26.3
//import net.minecraft.client.renderer.BindGroupLayouts;
//? if >=1.21.11 && <26.3
import net.minecraft.client.renderer.rendertype.RenderSetup;
//? if >=1.21.6 && <1.21.11
//import net.minecraft.client.renderer.RenderStateShard;
import fr.clixmods.livinghorizon.FarConfig;
import net.minecraft.client.renderer.rendertype.RenderType;

/**
 * Where the octahedral impostors are drawn ({@code impostorOctahedral}): a render type of the
 * game's, with a shader of the mod's, the colours of a page and its normal map beside them.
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
 * <p>From 1.21.6, where the game has render pipelines and the uniform blocks the shaders read;
 * 26.3's shaders take their includes and locations another way
 * ({@code octahedral_impostor_renderpearl}). Never under a shader pack, which would not know the
 * shader. Elsewhere the octahedral sheets are drawn a frame at a time, the nearest
 * ({@link ImpostorAtlas#octahedralShader()}).
 */
public final class OctahedralImpostors {
    /** The options a variant of the shader is made with: {@code impostorOctaBlend}, {@code impostorOctaParallax}, the normal maps. */
    static final int BLEND = 1, PARALLAX = 2, NORMALS = 4;

    /**
     * The variant for the options set now. The parallax reads the depth from the normal maps, so
     * it needs them; the normal maps are there only if the sheets were baked with them.
     */
    static int variant() {
        FarConfig config = FarConfig.get();
        boolean normals = ImpostorAtlas.octahedralNormals();
        return (config.impostorOctaBlend ? BLEND : 0) | (normals && config.impostorOctaParallax ? PARALLAX : 0)
                | (normals ? NORMALS : 0);
    }

    //? if >=26.3 {
    /*/^* Whether this game version can draw octahedral impostors. ^/
    public static final boolean SUPPORTED = true;

    /^* The pipeline of each variant, by {@link #variant}: made once, the first time it is drawn. ^/
    private static final RenderPipeline[] PIPELINES = new RenderPipeline[8];

    private static RenderPipeline pipeline(int variant) {
        RenderPipeline made = PIPELINES[variant];
        if (made != null) return made;
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "pipeline/octahedral_impostor_" + variant))
                .withVertexShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor_renderpearl"))
                .withFragmentShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor_renderpearl"))
                .withCull(false)
                .withColorTargetState(ColorTargetState.DEFAULT);
        if ((variant & BLEND) != 0) builder.withShaderDefine("BLEND");
        if ((variant & PARALLAX) != 0) builder.withShaderDefine("PARALLAX");
        if ((variant & NORMALS) != 0) builder.withShaderDefine("NORMALS").withBindGroupLayout(BindGroupLayouts.SAMPLER1);
        return PIPELINES[variant] = builder.build();
    }

    private static RenderType[][] types = new RenderType[8][16];

    /^* The render type of a page's octahedral sheets, for the options set now: one per page and variant. ^/
    public static RenderType type(int page) {
        int variant = variant();
        RenderType[] ofVariant = types[variant];
        if (page >= ofVariant.length) types[variant] = ofVariant = Arrays.copyOf(ofVariant, Math.max(page + 1, ofVariant.length * 2));
        RenderType type = ofVariant[page];
        if (type != null) return type;
        RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline(variant))
                .withTexture("Sampler0", ImpostorAtlas.id(page))
                .useLightmap();
        if ((variant & NORMALS) != 0) setup.withTexture("Sampler1", ImpostorAtlas.normalsId(page));
        return ofVariant[page] = RenderType.create("livinghorizon_octahedral_impostor_" + variant + "_" + page, setup.createRenderSetup());
    }
    *///?} elif >=1.21.6 {
    /** Whether this game version can draw octahedral impostors. */
    public static final boolean SUPPORTED = true;

    /** The pipeline of each variant, by {@link #variant}: made once, the first time it is drawn. */
    private static final RenderPipeline[] PIPELINES = new RenderPipeline[8];

    private static RenderPipeline pipeline(int variant) {
        RenderPipeline made = PIPELINES[variant];
        if (made != null) return made;
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "pipeline/octahedral_impostor_" + variant))
                .withVertexShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor"))
                .withFragmentShader(Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "core/octahedral_impostor"))
                .withCull(false);
        if ((variant & BLEND) != 0) builder.withShaderDefine("BLEND");
        if ((variant & PARALLAX) != 0) builder.withShaderDefine("PARALLAX");
        if ((variant & NORMALS) != 0) {
            builder.withShaderDefine("NORMALS");
            //? if >=26.2 {
            /*builder.withBindGroupLayout(BindGroupLayouts.SAMPLER1);
            *///?} else
            builder.withSampler("Sampler1");
        }
        return PIPELINES[variant] = builder.build();
    }

    private static RenderType[][] types = new RenderType[8][16];

    /** The render type of a page's octahedral sheets, for the options set now: one per page and variant. */
    public static RenderType type(int page) {
        int variant = variant();
        RenderType[] ofVariant = types[variant];
        if (page >= ofVariant.length) types[variant] = ofVariant = Arrays.copyOf(ofVariant, Math.max(page + 1, ofVariant.length * 2));
        RenderType type = ofVariant[page];
        if (type != null) return type;
        String name = "livinghorizon_octahedral_impostor_" + variant + "_" + page;
        //? if >=1.21.11 {
        RenderSetup.RenderSetupBuilder setup = RenderSetup.builder(pipeline(variant))
                .withTexture("Sampler0", ImpostorAtlas.id(page))
                .useLightmap();
        if ((variant & NORMALS) != 0) setup.withTexture("Sampler1", ImpostorAtlas.normalsId(page));
        return ofVariant[page] = RenderType.create(name, setup.createRenderSetup());
        //?} else {
        /*// Sampler0 and Sampler1 in the order they are added; the lightmap is Sampler2.
        RenderStateShard.MultiTextureStateShard.Builder textures = RenderStateShard.MultiTextureStateShard.builder()
                .add(ImpostorAtlas.id(page), true);
        if ((variant & NORMALS) != 0) textures.add(ImpostorAtlas.normalsId(page), true);
        RenderType.CompositeState state = RenderType.CompositeState.builder()
                .setTextureState(textures.build())
                .setLightmapState(RenderStateShard.LIGHTMAP)
                .createCompositeState(false);
        return ofVariant[page] = RenderType.create(name, 1536, pipeline(variant), state);
        *///?}
    }
    //?} else {
    /*/^* Whether this game version can draw octahedral impostors: not this one. ^/
    public static final boolean SUPPORTED = false;

    public static RenderType type(int page) {
        throw new UnsupportedOperationException("No octahedral impostors on this version");
    }
    *///?}

    private OctahedralImpostors() {
    }
}
