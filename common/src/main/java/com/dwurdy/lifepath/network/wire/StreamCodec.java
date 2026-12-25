package com.dwurdy.lifepath.network.wire;

import io.netty.buffer.ByteBuf;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/** Writes a {@code V} to a buffer and reads it back, in the same order. */
public interface StreamCodec<B extends ByteBuf, V> {

	V decode(B buf);

	void encode(B buf, V value);

	static <B extends ByteBuf, V> StreamCodec<B, V> of(BiConsumer<B, V> encoder,
			Function<B, V> decoder) {
		return new StreamCodec<>() {
			@Override
			public V decode(B buf) {
				return decoder.apply(buf);
			}

			@Override
			public void encode(B buf, V value) {
				encoder.accept(buf, value);
			}
		};
	}

	/** A codec for a value that carries no data. */
	static <B extends ByteBuf, V> StreamCodec<B, V> unit(V value) {
		return of((buf, v) -> { }, buf -> value);
	}

	default <O> StreamCodec<B, O> map(Function<? super V, ? extends O> to,
			Function<? super O, ? extends V> from) {
		return of((buf, o) -> encode(buf, from.apply(o)), buf -> to.apply(decode(buf)));
	}

	default <O> StreamCodec<B, O> apply(Function<StreamCodec<B, V>, StreamCodec<B, O>> operation) {
		return operation.apply(this);
	}

	/** Safe for a buffer subtype: a codec for a wider buffer accepts it. */
	@SuppressWarnings("unchecked")
	default <S extends B> StreamCodec<S, V> cast() {
		return (StreamCodec<S, V>) this;
	}

	static <B extends ByteBuf, C, T1> StreamCodec<B, C> composite(
			StreamCodec<? super B, T1> c1, Function<C, T1> g1, Function<T1, C> make) {
		return of((buf, v) -> c1.encode(buf, g1.apply(v)), buf -> make.apply(c1.decode(buf)));
	}

	static <B extends ByteBuf, C, T1, T2> StreamCodec<B, C> composite(
			StreamCodec<? super B, T1> c1, Function<C, T1> g1,
			StreamCodec<? super B, T2> c2, Function<C, T2> g2, BiFunction<T1, T2, C> make) {
		return of((buf, v) -> {
			c1.encode(buf, g1.apply(v));
			c2.encode(buf, g2.apply(v));
		}, buf -> make.apply(c1.decode(buf), c2.decode(buf)));
	}

	static <B extends ByteBuf, C, T1, T2, T3> StreamCodec<B, C> composite(
			StreamCodec<? super B, T1> c1, Function<C, T1> g1,
			StreamCodec<? super B, T2> c2, Function<C, T2> g2,
			StreamCodec<? super B, T3> c3, Function<C, T3> g3, Fn3<T1, T2, T3, C> make) {
		return of((buf, v) -> {
			c1.encode(buf, g1.apply(v));
			c2.encode(buf, g2.apply(v));
			c3.encode(buf, g3.apply(v));
		}, buf -> make.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf)));
	}

	static <B extends ByteBuf, C, T1, T2, T3, T4> StreamCodec<B, C> composite(
			StreamCodec<? super B, T1> c1, Function<C, T1> g1,
			StreamCodec<? super B, T2> c2, Function<C, T2> g2,
			StreamCodec<? super B, T3> c3, Function<C, T3> g3,
			StreamCodec<? super B, T4> c4, Function<C, T4> g4, Fn4<T1, T2, T3, T4, C> make) {
		return of((buf, v) -> {
			c1.encode(buf, g1.apply(v));
			c2.encode(buf, g2.apply(v));
			c3.encode(buf, g3.apply(v));
			c4.encode(buf, g4.apply(v));
		}, buf -> make.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf), c4.decode(buf)));
	}

	static <B extends ByteBuf, C, T1, T2, T3, T4, T5> StreamCodec<B, C> composite(
			StreamCodec<? super B, T1> c1, Function<C, T1> g1,
			StreamCodec<? super B, T2> c2, Function<C, T2> g2,
			StreamCodec<? super B, T3> c3, Function<C, T3> g3,
			StreamCodec<? super B, T4> c4, Function<C, T4> g4,
			StreamCodec<? super B, T5> c5, Function<C, T5> g5,
			Fn5<T1, T2, T3, T4, T5, C> make) {
		return of((buf, v) -> {
			c1.encode(buf, g1.apply(v));
			c2.encode(buf, g2.apply(v));
			c3.encode(buf, g3.apply(v));
			c4.encode(buf, g4.apply(v));
			c5.encode(buf, g5.apply(v));
		}, buf -> make.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf), c4.decode(buf),
				c5.decode(buf)));
	}

	static <B extends ByteBuf, C, T1, T2, T3, T4, T5, T6> StreamCodec<B, C> composite(
			StreamCodec<? super B, T1> c1, Function<C, T1> g1,
			StreamCodec<? super B, T2> c2, Function<C, T2> g2,
			StreamCodec<? super B, T3> c3, Function<C, T3> g3,
			StreamCodec<? super B, T4> c4, Function<C, T4> g4,
			StreamCodec<? super B, T5> c5, Function<C, T5> g5,
			StreamCodec<? super B, T6> c6, Function<C, T6> g6,
			Fn6<T1, T2, T3, T4, T5, T6, C> make) {
		return of((buf, v) -> {
			c1.encode(buf, g1.apply(v));
			c2.encode(buf, g2.apply(v));
			c3.encode(buf, g3.apply(v));
			c4.encode(buf, g4.apply(v));
			c5.encode(buf, g5.apply(v));
			c6.encode(buf, g6.apply(v));
		}, buf -> make.apply(c1.decode(buf), c2.decode(buf), c3.decode(buf), c4.decode(buf),
				c5.decode(buf), c6.decode(buf)));
	}

	@FunctionalInterface
	interface Fn3<A, B, C, R> {
		R apply(A a, B b, C c);
	}

	@FunctionalInterface
	interface Fn4<A, B, C, D, R> {
		R apply(A a, B b, C c, D d);
	}

	@FunctionalInterface
	interface Fn5<A, B, C, D, E, R> {
		R apply(A a, B b, C c, D d, E e);
	}

	@FunctionalInterface
	interface Fn6<A, B, C, D, E, F, R> {
		R apply(A a, B b, C c, D d, E e, F f);
	}
}
