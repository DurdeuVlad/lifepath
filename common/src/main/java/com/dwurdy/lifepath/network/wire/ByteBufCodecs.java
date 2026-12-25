package com.dwurdy.lifepath.network.wire;

import com.mojang.serialization.Codec;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The basic {@link StreamCodec}s Lifepath's packets are built from. */
public final class ByteBufCodecs {
	/** Most entries to reserve room for before a single one has been read. */
	private static final int MAX_INITIAL_SIZE = 65536;

	public static final StreamCodec<FriendlyByteBuf, Boolean> BOOL =
			StreamCodec.of(FriendlyByteBuf::writeBoolean, FriendlyByteBuf::readBoolean);
	public static final StreamCodec<FriendlyByteBuf, Integer> INT =
			StreamCodec.of(FriendlyByteBuf::writeInt, FriendlyByteBuf::readInt);
	public static final StreamCodec<FriendlyByteBuf, Integer> VAR_INT =
			StreamCodec.of(FriendlyByteBuf::writeVarInt, FriendlyByteBuf::readVarInt);
	public static final StreamCodec<FriendlyByteBuf, Long> VAR_LONG =
			StreamCodec.of(FriendlyByteBuf::writeVarLong, FriendlyByteBuf::readVarLong);
	public static final StreamCodec<FriendlyByteBuf, Double> DOUBLE =
			StreamCodec.of(FriendlyByteBuf::writeDouble, FriendlyByteBuf::readDouble);
	public static final StreamCodec<FriendlyByteBuf, String> STRING_UTF8 =
			StreamCodec.of(FriendlyByteBuf::writeUtf, FriendlyByteBuf::readUtf);
	public static final StreamCodec<FriendlyByteBuf, ResourceLocation> RESOURCE_LOCATION =
			StreamCodec.of(FriendlyByteBuf::writeResourceLocation,
					FriendlyByteBuf::readResourceLocation);
	public static final StreamCodec<FriendlyByteBuf, Component> COMPONENT =
			StreamCodec.of(FriendlyByteBuf::writeComponent, FriendlyByteBuf::readComponent);

	private ByteBufCodecs() {
	}

	public static <B extends FriendlyByteBuf, V>
			Function<StreamCodec<B, V>, StreamCodec<B, List<V>>> list() {
		return element -> collection(ArrayList::new, element).map(list -> list, ArrayList::new);
	}

	public static <B extends FriendlyByteBuf, V, C extends Collection<V>>
			Function<StreamCodec<B, V>, StreamCodec<B, C>> collection(IntFunction<C> make) {
		return element -> collection(make, element);
	}

	public static <B extends FriendlyByteBuf, V, C extends Collection<V>> StreamCodec<B, C>
			collection(IntFunction<C> make, StreamCodec<? super B, V> element) {
		return StreamCodec.of((buf, values) -> {
			buf.writeVarInt(values.size());
			for (V value : values) {
				element.encode(buf, value);
			}
		}, buf -> {
			int size = readSize(buf);
			C values = make.apply(Math.min(size, MAX_INITIAL_SIZE));
			for (int i = 0; i < size; i++) {
				values.add(element.decode(buf));
			}
			return values;
		});
	}

	public static <B extends FriendlyByteBuf, K, V, M extends Map<K, V>> StreamCodec<B, M> map(
			IntFunction<? extends M> make, StreamCodec<? super B, K> key,
			StreamCodec<? super B, V> value) {
		return StreamCodec.of((buf, map) -> {
			buf.writeVarInt(map.size());
			map.forEach((k, v) -> {
				key.encode(buf, k);
				value.encode(buf, v);
			});
		}, buf -> {
			int size = readSize(buf);
			M map = make.apply(Math.min(size, MAX_INITIAL_SIZE));
			for (int i = 0; i < size; i++) {
				K k = key.decode(buf);
				map.put(k, value.decode(buf));
			}
			return map;
		});
	}

	/** Sends {@code codec}'s NBT form, refusing input above the accounter's limit. */
	public static <V> StreamCodec<FriendlyByteBuf, V> fromCodec(Codec<V> codec,
			Supplier<NbtAccounter> limit) {
		return StreamCodec.of((buf, value) -> {
			Tag tag = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow(false, message -> {
				throw new EncoderException("Failed to encode: " + message);
			});
			// 1.20.1 can only write compounds at the top level.
			CompoundTag wrapper = new CompoundTag();
			wrapper.put("v", tag);
			buf.writeNbt(wrapper);
		}, buf -> {
			CompoundTag wrapper = buf.readNbt(limit.get());
			if (wrapper == null || !wrapper.contains("v")) {
				throw new DecoderException("Expected a compound tag");
			}
			return codec.parse(NbtOps.INSTANCE, wrapper.get("v")).getOrThrow(false, message -> {
				throw new DecoderException("Failed to decode: " + message);
			});
		});
	}

	private static int readSize(FriendlyByteBuf buf) {
		int size = buf.readVarInt();
		if (size < 0) {
			throw new DecoderException("Negative size " + size);
		}
		return size;
	}
}
