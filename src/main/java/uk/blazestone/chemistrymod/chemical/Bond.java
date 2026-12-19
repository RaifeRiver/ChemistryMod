package uk.blazestone.chemistrymod.chemical;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record Bond(int a, int b, int count) {
	public static final Codec<Bond> CODEC = RecordCodecBuilder.create((instance) -> instance.group(
			Codec.INT.fieldOf("a").forGetter(Bond::a),
			Codec.INT.fieldOf("b").forGetter(Bond::b),
			Codec.INT.fieldOf("count").forGetter(Bond::count)
	).apply(instance, Bond::new));

	public static final StreamCodec<ByteBuf, Bond> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.INT, Bond::a,
			ByteBufCodecs.INT, Bond::b,
			ByteBufCodecs.INT, Bond::count,
			Bond::new
	);

	@Override
	public boolean equals(Object other) {
		if (other instanceof Bond(int a2, int b2, int count2)) {
			return count == count2 && (a == a2 ? b == b2 : (a == b2 && b == a2));
		}
		return false;
	}
}
