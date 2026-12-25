package com.dwurdy.lifepath.util;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Codec helpers that Minecraft 1.20.1's DataFixerUpper lacks.
 *
 * <p>{@code optionalFieldOf} on 1.20.1 treats a malformed value as a missing
 * one, so a typo in a datapack, or a damaged save, would silently become the
 * default. These fields report the error instead, as 1.21 does.
 */
public final class StrictCodecs {
	private StrictCodecs() {
	}

	/** An optional field: absent is empty, malformed is an error. */
	public static <A> MapCodec<Optional<A>> optional(Codec<A> codec, String name) {
		return new StrictOptionalField<>(name, codec);
	}

	/** An optional field with a default that is not written back when unchanged. */
	public static <A> MapCodec<A> optional(Codec<A> codec, String name, A fallback) {
		return optional(codec, name).xmap(value -> value.orElse(fallback),
				value -> Objects.equals(value, fallback) ? Optional.empty() : Optional.of(value));
	}

	/** {@code codec}, with {@code check} applied both when reading and writing. */
	public static <A> Codec<A> validate(Codec<A> codec, Function<A, DataResult<A>> check) {
		return codec.flatXmap(check, check);
	}

	private static final class StrictOptionalField<A> extends MapCodec<Optional<A>> {
		private final String name;
		private final Codec<A> codec;

		private StrictOptionalField(String name, Codec<A> codec) {
			this.name = name;
			this.codec = codec;
		}

		@Override
		public <T> DataResult<Optional<A>> decode(DynamicOps<T> ops, MapLike<T> input) {
			T value = input.get(name);
			return value == null ? DataResult.success(Optional.empty())
					: codec.parse(ops, value).map(Optional::of);
		}

		@Override
		public <T> RecordBuilder<T> encode(Optional<A> input, DynamicOps<T> ops,
				RecordBuilder<T> prefix) {
			return input.isPresent() ? prefix.add(name, codec.encodeStart(ops, input.get())) : prefix;
		}

		@Override
		public <T> Stream<T> keys(DynamicOps<T> ops) {
			return Stream.of(ops.createString(name));
		}

		@Override
		public String toString() {
			return "StrictOptionalField[" + name + ": " + codec + "]";
		}
	}
}
