package snownee.snow.network;

import java.util.Objects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import snownee.kiwi.network.KPacketSender;
import snownee.kiwi.network.KiwiPacket;
import snownee.kiwi.network.PayloadContext;
import snownee.kiwi.network.PlayPacketHandler;
import snownee.snow.SnowRealMagic;

@KiwiPacket
public record SSnowLandEffectPacket(BlockPos pos, byte originLayers, byte layers) implements CustomPacketPayload {
	public static final Type<SSnowLandEffectPacket> TYPE = new CustomPacketPayload.Type<>(SnowRealMagic.id("land_effect"));

	private static final RandomSource RANDOM = RandomSource.create();

	public void sendToAround(ServerLevel level) {
		KPacketSender.sendToAround(this, level, null, pos, 16);
	}

	@Override
	public Type<SSnowLandEffectPacket> type() {
		return TYPE;
	}


	public static class Handler implements PlayPacketHandler<SSnowLandEffectPacket> {
		public static final StreamCodec<RegistryFriendlyByteBuf, SSnowLandEffectPacket> STREAM_CODEC = StreamCodec.composite(
				BlockPos.STREAM_CODEC,
				SSnowLandEffectPacket::pos,
				ByteBufCodecs.BYTE,
				SSnowLandEffectPacket::originLayers,
				ByteBufCodecs.BYTE,
				SSnowLandEffectPacket::layers,
				SSnowLandEffectPacket::new
		);

		@Override
		public void handle(SSnowLandEffectPacket packet, PayloadContext payloadContext) {
			payloadContext.execute(() -> {
				ClientLevel level = Objects.requireNonNull(Minecraft.getInstance().level);
				double offsetY = packet.originLayers / 8D;
				int times = packet.layers * 10;
				for (int i = 0; i < times; ++i) {
					double d0 = RANDOM.nextGaussian() * 0.1D;
					double d1 = RANDOM.nextGaussian() * 0.02D;
					double d2 = RANDOM.nextGaussian() * 0.1D;
					level.addParticle(
							ParticleTypes.SNOWFLAKE,
							packet.pos.getX() + RANDOM.nextFloat(),
							packet.pos.getY() + offsetY,
							packet.pos.getZ() + RANDOM.nextFloat(),
							d0,
							d1,
							d2);
				}
				BlockSoundSet soundSet = Blocks.SNOW.defaultBlockState().getSounds(level);
				level.playLocalSound(
						packet.pos.getX() + 0.5D,
						packet.pos.getY() + 0.5D,
						packet.pos.getZ() + 0.5D,
						soundSet.placeSound().orElseThrow().value(),
						SoundSource.BLOCKS,
						(soundSet.volume() + 1) / 2F,
						soundSet.pitch() * 0.8F,
						false);
			});
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, SSnowLandEffectPacket> streamCodec() {
			return STREAM_CODEC;
		}
	}
}
