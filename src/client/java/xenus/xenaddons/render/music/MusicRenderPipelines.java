package xenus.xenaddons.render.music;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.PrimitiveTopology;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import xenus.xenaddons.XenAddons;

public final class MusicRenderPipelines {
    public static final String CUSTOM_DATA = "CustomData";
    public static final String COLOR_2 = "Color2";
    public static final String SHADER_PROPERTIES = "ShadowProps";

    public static VertexFormat FORMAT;

    public static RenderPipeline ROUNDED_RECT;
    public static RenderPipeline LIQUID_GLASS;
    public static RenderPipeline IMAGE;
    public static RenderPipeline MSDF_FONT;

    private static volatile boolean initialized;
    private static volatile boolean available;

    private MusicRenderPipelines() {}

    private static RenderPipeline register(String name, boolean textured, VertexFormat format) {
        RenderPipeline.Builder builder = RenderPipeline.builder()
            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
            .withLocation(id("pipeline/" + name))
            .withVertexShader(id("core/" + name))
            .withFragmentShader(id("core/" + name))
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withCull(false)
            .withVertexBinding(0, format)
            .withPrimitiveTopology(PrimitiveTopology.QUADS);
        if (textured) {
            builder.withBindGroupLayout(BindGroupLayouts.SAMPLER0);
        }
        return RenderPipelines.register(builder.build());
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("xenaddons", path);
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;

        try {
            VertexFormat format = VertexFormat.builder(0)
                .addAttribute("Position", GpuFormat.RGB32_FLOAT)
                .addAttribute("Color", GpuFormat.RGBA8_UNORM)
                .addAttribute("UV0", GpuFormat.RG32_FLOAT)
                .addAttribute(CUSTOM_DATA, GpuFormat.RGBA32_FLOAT)
                .addAttribute(COLOR_2, GpuFormat.RGBA8_UNORM)
                .addAttribute(SHADER_PROPERTIES, GpuFormat.RGBA32_FLOAT)
                .build();

            RenderPipeline roundedRect = register("rounded_rect", false, format);
            RenderPipeline liquidGlass = register("liquid_glass", true, format);
            RenderPipeline image = register("image", true, format);
            RenderPipeline msdfFont = register("msdf_font", true, format);

            FORMAT = format;
            ROUNDED_RECT = roundedRect;
            LIQUID_GLASS = liquidGlass;
            IMAGE = image;
            MSDF_FONT = msdfFont;
            available = true;
        } catch (RuntimeException exception) {
            XenAddons.LOGGER.error(
                "Music render pipelines could not be initialized; using the standard Spotify display instead",
                exception
            );
        }
    }

    public static boolean isAvailable() {
        init();
        return available;
    }
}
