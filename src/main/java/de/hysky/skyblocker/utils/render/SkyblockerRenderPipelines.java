package de.hysky.skyblocker.utils.render;

import java.util.Optional;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.BlockRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.DebugPrimitiveRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.LineRenderPipelineVariant;

import de.hysky.skyblocker.SkyblockerMod;
import de.hysky.skyblocker.annotations.Init;
import de.hysky.skyblocker.compatibility.IrisCompatibility;

public class SkyblockerRenderPipelines {
	// 26.4 removed the static debug and line pipelines and their snippets; vanilla now builds them on demand
	// from a variant and an OIT stage. The snippets below rebuild what we used to inherit.

	// Base snippets: shaders, layouts and vertex format only, so they can be shared by the OIT pipelines.
	/** Matches {@link RenderPipelines#debugPrimitive} with the quads variant. */
	private static final RenderPipeline.Snippet DEBUG_FILLED_SNIPPET = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withVertexShader("core/position_color")
			.withFragmentShader("core/position_color")
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.buildSnippet();
	/** Matches {@link RenderPipelines#lines}. */
	private static final RenderPipeline.Snippet LINES_SNIPPET = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.FOG)
			.withVertexShader("core/rendertype_lines")
			.withFragmentShader("core/rendertype_lines")
			.withCull(false)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH)
			.withPrimitiveTopology(PrimitiveTopology.LINES)
			.buildSnippet();
	/** The colour and depth state vanilla gives debug primitives outside of OIT. */
	private static final RenderPipeline.Snippet TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET = RenderPipeline.builder()
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.buildSnippet();

	private static final RenderPipeline.Snippet FILLED_BOX_BASE_SNIPPET = RenderPipeline.builder(DEBUG_FILLED_SNIPPET)
			.withVertexShader(SkyblockerMod.id("core/filled_box"))
			.withBindGroupLayout(SkyblockerBindGroupLayouts.BOX_DATA)
			.withVertexBinding(0, DefaultVertexFormat.POSITION)
			.buildSnippet();
	private static final RenderPipeline.Snippet OUTLINED_BOX_BASE_SNIPPET = RenderPipeline.builder(LINES_SNIPPET)
			.withVertexShader(SkyblockerMod.id("core/outlined_box"))
			.withBindGroupLayout(SkyblockerBindGroupLayouts.OUTLINED_BOX_DATA)
			.withVertexBinding(0, SkyblockerVertexFormats.POSITION_NORMAL)
			.buildSnippet();
	/// From {@link RenderPipelines#gui} with a textured variant
	private static final RenderPipeline.Snippet TEXTURE_BASE_SNIPPET = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexShader("core/position_tex_color")
			.withFragmentShader("core/position_tex_color")
			.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withCull(false)
			.buildSnippet();
	private static final RenderPipeline.Snippet TEXTURE_SNIPPET = RenderPipeline.builder(TEXTURE_BASE_SNIPPET)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.buildSnippet();

	// Vanilla pipelines that used to be constants
	public static final RenderPipeline LINES = RenderPipelines.lines(new RenderPipelines.LinesParameters(LineRenderPipelineVariant.SOLID, null));
	public static final OitPipelineSet OIT_LINES_TRANSLUCENT = OitPipelineSet.of(stage -> RenderPipelines.lines(new RenderPipelines.LinesParameters(LineRenderPipelineVariant.TRANSLUCENT_NO_DEPTH_WRITE, stage)));
	public static final RenderPipeline DEBUG_QUADS = RenderPipelines.debugPrimitive(new RenderPipelines.DebugPrimitiveParameters(DebugPrimitiveRenderPipelineVariant.QUADS, null));
	public static final OitPipelineSet OIT_DEBUG_QUADS = OitPipelineSet.of(stage -> RenderPipelines.debugPrimitive(new RenderPipelines.DebugPrimitiveParameters(DebugPrimitiveRenderPipelineVariant.QUADS, stage)));
	/** Vanilla's {@code debugFilledBox()} render type uses the same pipeline as debug quads. */
	public static final RenderPipeline DEBUG_FILLED_BOX = DEBUG_QUADS;
	public static final OitPipelineSet OIT_DEBUG_FILLED_BOX = OIT_DEBUG_QUADS;
	public static final RenderPipeline TRANSLUCENT_BLOCK = RenderPipelines.block(new RenderPipelines.BlockParameters(BlockRenderPipelineVariant.TRANSLUCENT, null));
	public static final OitPipelineSet OIT_TRANSLUCENT_BLOCK = OitPipelineSet.of(stage -> RenderPipelines.block(new RenderPipelines.BlockParameters(BlockRenderPipelineVariant.TRANSLUCENT, stage)));

	// Instancing
	public static final RenderPipeline FILLED_INSTANCED = RenderPipeline.builder(FILLED_BOX_BASE_SNIPPET, TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/debug_filled_box_instanced"))
			.build();
	public static final RenderPipeline FILLED_THROUGH_WALLS_INSTANCED = RenderPipeline.builder(FILLED_BOX_BASE_SNIPPET, TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/debug_filled_box_through_walls_instanced"))
			.withDepthStencilState(Optional.empty())
			.build();
	public static final OitPipelineSet OIT_FILLED_INSTANCED = OitPipelineSet.create("debug_filled_box_instanced", () -> RenderPipeline.builder(FILLED_BOX_BASE_SNIPPET));
	/** Similar to {@link #DEBUG_FILLED_BOX} */
	public static final RenderPipeline FILLED_THROUGH_WALLS = RenderPipeline.builder(DEBUG_FILLED_SNIPPET, TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/debug_filled_box_through_walls"))
			.withDepthStencilState(Optional.empty())
			.build();
	public static final RenderPipeline OUTLINED_BOX_INSTANCED = RenderPipeline.builder(OUTLINED_BOX_BASE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/outlined_box_instanced"))
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withDepthStencilState(DepthStencilState.DEFAULT)
			.build();
	public static final RenderPipeline OUTLINED_BOX_THROUGH_WALLS_INSTANCED = RenderPipeline.builder(OUTLINED_BOX_BASE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/outlined_box_through_walls_instanced"))
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withDepthStencilState(Optional.empty())
			.build();
	public static final OitPipelineSet OIT_OUTLINED_BOX_INSTANCED = OitPipelineSet.create("outlined_box_instanced", () -> RenderPipeline.builder(OUTLINED_BOX_BASE_SNIPPET));

	// Normal
	/** Similar to {@link #LINES} */
	public static final RenderPipeline LINES_THROUGH_WALLS = RenderPipeline.builder(LINES_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/lines_through_walls"))
			.withColorTargetState(ColorTargetState.DEFAULT)
			.withDepthStencilState(Optional.empty())
			.build();
	/** Similar to {@link #DEBUG_QUADS}  */
	public static final RenderPipeline QUADS_THROUGH_WALLS = RenderPipeline.builder(DEBUG_FILLED_SNIPPET, TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/debug_quads_through_walls"))
			.withDepthStencilState(Optional.empty())
			.build();
	/** Similar to the textured GUI pipeline */
	public static final RenderPipeline TEXTURE = RenderPipeline.builder(TEXTURE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/texture"))
			.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
			.build();
	public static final RenderPipeline TEXTURE_THROUGH_WALLS = RenderPipeline.builder(TEXTURE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/texture_through_walls"))
			.withDepthStencilState(Optional.empty())
			.build();
	public static final OitPipelineSet OIT_TEXTURE = OitPipelineSet.create("texture", () -> RenderPipeline.builder(TEXTURE_BASE_SNIPPET));
	public static final RenderPipeline CYLINDER = RenderPipeline.builder(DEBUG_FILLED_SNIPPET, TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/cylinder"))
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLE_STRIP)
			.build();
	public static final OitPipelineSet OIT_CYLINDER = OitPipelineSet.create("cylinder", () -> RenderPipeline.builder(DEBUG_FILLED_SNIPPET)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLE_STRIP));
	public static final RenderPipeline CIRCLE = RenderPipeline.builder(DEBUG_FILLED_SNIPPET, TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/circle"))
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLE_FAN)
			.build();
	public static final OitPipelineSet OIT_CIRCLE = OitPipelineSet.create("circle", () -> RenderPipeline.builder(DEBUG_FILLED_SNIPPET)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLE_FAN));
	public static final RenderPipeline CIRCLE_LINES = RenderPipeline.builder(DEBUG_FILLED_SNIPPET, TRANSLUCENT_NO_DEPTH_WRITE_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/circle_lines"))
			.build();
	public static final OitPipelineSet OIT_CIRCLE_LINES = OitPipelineSet.create("circle_lines", () -> RenderPipeline.builder(DEBUG_FILLED_SNIPPET));
	/** Drawn in GUIs through {@link GuiHelper#blurredRectangle}. */
	public static final RenderPipeline BLURRED_RECTANGLE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
			.withLocation(SkyblockerMod.id("pipeline/blurred_rectangle"))
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
			.withVertexShader("core/position_color")
			.withFragmentShader(SkyblockerMod.id("core/box_blur"))
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
			.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.build();

	/**
	 * Assigns the pipelines to Iris programs. 26.4 has no way to register mod pipelines for precompilation,
	 * so they are compiled the first time they are drawn.
	 */
	@Init
	public static void init() {
		IrisCompatibility.assignPipelines();
	}
}
