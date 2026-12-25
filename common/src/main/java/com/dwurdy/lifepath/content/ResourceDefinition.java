package com.dwurdy.lifepath.content;

import com.dwurdy.lifepath.util.StrictCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.dwurdy.lifepath.content.AbilityDefinition.SpecNode;
import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * A data-defined player resource (M4-5, GAMEDESIGN §14/§18): a bounded meter —
 * {@code [min, max]}, a starting {@code defaultValue}, signed
 * {@code regenPerSecond} (negative = drain), and ordered {@code bands} that tie
 * meter ranges to effects. The Iceborn temperature meter is the driving case —
 * nothing here is content-specific.
 *
 * <p><b>Band semantics:</b> a band is an inclusive {@code [lo, hi]} range with
 * two effect channels:
 * <ul>
 *   <li>{@code effects[]} — sustained status effects: applied on entry and
 *       <i>refreshed every resource sweep while inside</i>, then removed when
 *       the meter leaves the band ("applies Weakness while inside" = an
 *       effects entry, not a one-shot).</li>
 *   <li>{@code actions[]} — embedded vocabulary actions fired <b>exactly once
 *       on entry</b> (a band crossing), never on exit and never per-tick.
 *       Crossing detection happens at mutation time, so relogging while inside
 *       a band does not re-fire actions (sustained effects resume on the next
 *       sweep, by design).</li>
 * </ul>
 *
 * <p>Malformed data fails the file at load: {@code min >= max}, a default
 * outside {@code [min, max]}, a non-finite regen, a reversed range, or
 * overlapping bands all reject the file rather than silently clamping.
 *
 * <p><b>Reload caveat:</b> bands are resolved at mutation time, so a datapack
 * reload that reshapes bands does not retroactively fire transitions — a
 * removed band's sustained status effects linger until natural expiry, and new
 * bands take effect on the next sweep/mutation without an ENTER event.
 * <b>Depth cap:</b> band actions that re-mutate the same resource are
 * recursion-capped; when the cap trips the value write has already landed —
 * world-side effects of the resting band are skipped for that pass (logged).
 */
public record ResourceDefinition(ResourceLocation id, String displayName,
		double min, double max,
		double defaultValue, double regenPerSecond, List<Band> bands,
		java.util.Optional<ResourceLocation> icon) {

	/** Back-compatible constructor for call sites predating {@code icon} (M12-1). */
	public ResourceDefinition(ResourceLocation id, String displayName, double min,
			double max, double defaultValue, double regenPerSecond,
			List<Band> bands) {
		this(id, displayName, min, max, defaultValue, regenPerSecond, bands,
				java.util.Optional.empty());
	}

	/** Back-compatible constructor — display name defaults to the id path. */
	public ResourceDefinition(ResourceLocation id, double min, double max,
			double defaultValue, double regenPerSecond, List<Band> bands) {
		this(id, id.getPath(), min, max, defaultValue, regenPerSecond, bands);
	}

	/**
	 * A sustained band status effect: {@code effect} id + {@code duration_ticks}
	 * (should exceed the resource tick interval — reapplied each sweep) +
	 * {@code amplifier}.
	 */
	public record BandEffect(ResourceLocation effect, int durationTicks, int amplifier) {
		public static final Codec<BandEffect> CODEC = RecordCodecBuilder.create(i -> i.group(
				ResourceLocation.CODEC.fieldOf("effect").forGetter(BandEffect::effect),
				StrictCodecs.optional(Codec.intRange(1, 20 * 3600), "duration_ticks", 60)
						.forGetter(BandEffect::durationTicks),
				StrictCodecs.optional(Codec.intRange(0, 255), "amplifier", 0)
						.forGetter(BandEffect::amplifier))
				.apply(i, BandEffect::new));
	}

	private static final Codec<List<Double>> RANGE = Codec.DOUBLE.listOf()
			.flatXmap(list -> list.size() == 2
					&& Double.isFinite(list.get(0)) && Double.isFinite(list.get(1))
							? DataResult.success(list)
							: DataResult.error(() -> "range must be [lo, hi] finite doubles"),
					DataResult::success);

	/** Inclusive {@code [lo, hi]} meter range + sustained effects + entry actions.
	 * {@code name} is a display string for HUD/UI band labels (M6-3). */
	public record Band(String name, double lo, double hi, List<BandEffect> effects,
			List<SpecNode> actions) {
		public Band(double lo, double hi, List<BandEffect> effects,
				List<SpecNode> actions) {
			this("", lo, hi, effects, actions);
		}

		public static final Codec<Band> CODEC = RecordCodecBuilder.create(i -> i.group(
				StrictCodecs.optional(Codec.STRING, "name", "").forGetter(Band::name),
				RANGE.fieldOf("range").forGetter(b -> List.of(b.lo(), b.hi())),
				StrictCodecs.optional(BandEffect.CODEC.listOf(), "effects", List.of())
						.forGetter(Band::effects),
				StrictCodecs.optional(SpecNode.CODEC.listOf(), "actions", List.of())
						.forGetter(Band::actions))
				.apply(i, (name, range, effects, actions) -> new Band(name,
						range.get(0), range.get(1), effects, actions)));
	}

	/** The datapack file shape for {@code data/<ns>/resource/<name>.json}. */
	public record ResourceFile(String displayName, double min, double max,
			double defaultValue, double regenPerSecond, List<Band> bands,
			java.util.Optional<String> icon) {
		private static final Codec<Double> BOUNDED_DOUBLE =
				Codec.doubleRange(-1.0e9, 1.0e9);

		public static final Codec<ResourceFile> CODEC = RecordCodecBuilder.create(i -> i.group(
				StrictCodecs.optional(Codec.STRING, "display_name", "")
						.forGetter(ResourceFile::displayName),
				BOUNDED_DOUBLE.fieldOf("min").forGetter(ResourceFile::min),
				BOUNDED_DOUBLE.fieldOf("max").forGetter(ResourceFile::max),
				StrictCodecs.optional(BOUNDED_DOUBLE, "default")
						.forGetter(f -> java.util.Optional.of(f.defaultValue())),
				StrictCodecs.optional(BOUNDED_DOUBLE, "regen_per_second", 0.0)
						.forGetter(ResourceFile::regenPerSecond),
				StrictCodecs.optional(Band.CODEC.listOf(), "bands", List.of())
						.forGetter(ResourceFile::bands),
				StrictCodecs.optional(Codec.STRING, "icon")
						.forGetter(ResourceFile::icon))
				.apply(i, (name, min, max, def, regen, bands, icon) -> new ResourceFile(name,
						min, max, def.orElse(min), regen, bands, icon)));
	}

	/**
	 * Decodes + validates: {@code min < max}, default inside {@code [min,max]},
	 * band ranges ordered ({@code lo <= hi}), within {@code [min,max]}, and
	 * non-overlapping. Throws on violation — the loader ERRORs and skips.
	 */
	public static ResourceDefinition fromFile(ResourceLocation id, ResourceFile file) {
		if (!(file.min() < file.max())) {
			throw new IllegalArgumentException("resource " + id + " requires min < max");
		}
		if (file.defaultValue() < file.min() || file.defaultValue() > file.max()) {
			throw new IllegalArgumentException("resource " + id + " default outside [min,max]");
		}
		List<Band> sorted = file.bands().stream()
				.sorted(Comparator.comparingDouble(Band::lo)).toList();
		double prevHi = Double.NEGATIVE_INFINITY;
		for (Band b : sorted) {
			if (!(b.lo() <= b.hi()) || b.lo() < file.min() || b.hi() > file.max()) {
				throw new IllegalArgumentException("resource " + id
						+ " band [" + b.lo() + "," + b.hi() + "] must satisfy min<=lo<=hi<=max");
			}
			if (b.lo() <= prevHi) {
				throw new IllegalArgumentException("resource " + id + " has overlapping bands");
			}
			prevHi = b.hi();
		}
		return new ResourceDefinition(id,
				file.displayName().isEmpty() ? id.getPath() : file.displayName(),
				file.min(), file.max(), file.defaultValue(),
				file.regenPerSecond(), sorted,
				file.icon().map(raw -> IconRef.resolve("resource", id, raw)));
	}

	/** Index of the band containing {@code value}, or -1 when in no band. */
	public static int bandOf(@Nullable ResourceDefinition def, double value) {
		if (def == null) {
			return -1;
		}
		for (int i = 0; i < def.bands().size(); i++) {
			Band b = def.bands().get(i);
			if (value >= b.lo() && value <= b.hi()) {
				return i;
			}
		}
		return -1;
	}
}
