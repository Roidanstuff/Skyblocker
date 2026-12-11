package de.hysky.skyblocker.utils.render;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import org.jspecify.annotations.Nullable;

import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;

import de.hysky.skyblocker.SkyblockerMod;

/**
 * The pipelines a primitive is drawn with when improved transparency (OIT) is on, one per {@link OitStage}.
 *
 * <p>Minecraft 26.4 removed its own {@code OitPipelineSet}. Vanilla now describes the same thing as a
 * {@code Function<@Nullable OitStage, RenderPipeline>}, as in {@code RenderSetup.builder(...)}.
 */
@FunctionalInterface
public interface OitPipelineSet {
	RenderPipeline getPipeline(OitStage stage);

	/**
	 * Wraps a vanilla dynamic pipeline such as {@code stage -> RenderPipelines.lines(...)}.
	 */
	static OitPipelineSet of(Function<@Nullable OitStage, RenderPipeline> pipelines) {
		return pipelines::apply;
	}

	/**
	 * Builds the three stage pipelines the way vanilla's {@code finishDynamicPipeline} does: each starts from
	 * {@code base}, which must not set a colour target or depth state, and adds that stage's OIT snippet.
	 *
	 * @param name used for the pipeline locations, e.g. {@code pipeline/oit_accumulate_<name>}
	 * @param base supplies a fresh builder for each stage, because a builder can only be built once
	 */
	static OitPipelineSet create(String name, Supplier<RenderPipeline.Builder> base) {
		Map<OitStage, RenderPipeline> pipelines = new EnumMap<>(OitStage.class);

		for (OitStage stage : OitStage.values()) {
			RenderPipeline.Builder builder = base.get();
			builder.withSnippet(switch (stage) {
				case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
				case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
				case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
			});
			builder.withLocation(SkyblockerMod.id("pipeline/oit_" + stage.name().toLowerCase(Locale.ROOT) + "_" + name));
			pipelines.put(stage, builder.build());
		}

		return pipelines::get;
	}
}
