package io.github.ismagoat.zenkai;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

public final class Net {
	private Net() {}

	/** Client → server: a key was pressed or released. spell = -1 is the "charge energy" key. */
	public record Cast(int spell, boolean press) implements CustomPacketPayload {
		public static final Type<Cast> TYPE = new Type<>(ZenkaiMod.id("cast"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Cast> CODEC = StreamCodec.of(
			(b, p) -> { b.writeVarInt(p.spell + 1); b.writeBoolean(p.press); },
			b -> new Cast(b.readVarInt() - 1, b.readBoolean()));
		@Override public Type<Cast> type() { return TYPE; }
	}

	/** Server → client: own energy, charge of the attack being held (-1 = none, 0 to 1 = power, 1 to 2 = destruction), toggles and cooldowns. */
	public record State(float energy, float max, float charge, int flags, int[] cooldowns) implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(ZenkaiMod.id("state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
			(b, p) -> { b.writeFloat(p.energy); b.writeFloat(p.max); b.writeFloat(p.charge); b.writeVarInt(p.flags); b.writeVarIntArray(p.cooldowns); },
			b -> new State(b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarIntArray(64)));
		@Override public Type<State> type() { return TYPE; }
	}

	/** Server → client: start (or refresh, same id) an effect. dir is a speed in blocks per tick for moving effects. */
	public record Fx(int kind, int id, int owner, Vec3 pos, Vec3 dir, float size, int color, int age, int duration) implements CustomPacketPayload {
		public static final Type<Fx> TYPE = new Type<>(ZenkaiMod.id("fx"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.kind); b.writeVarInt(p.id); b.writeVarInt(p.owner);
			b.writeDouble(p.pos.x); b.writeDouble(p.pos.y); b.writeDouble(p.pos.z);
			b.writeFloat((float) p.dir.x); b.writeFloat((float) p.dir.y); b.writeFloat((float) p.dir.z);
			b.writeFloat(p.size); b.writeInt(p.color); b.writeVarInt(p.age); b.writeVarInt(p.duration);
		}, b -> new Fx(b.readVarInt(), b.readVarInt(), b.readVarInt(),
			new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
			new Vec3(b.readFloat(), b.readFloat(), b.readFloat()),
			b.readFloat(), b.readInt(), b.readVarInt(), b.readVarInt()));
		@Override public Type<Fx> type() { return TYPE; }
	}

	public record FxStop(int id) implements CustomPacketPayload {
		public static final Type<FxStop> TYPE = new Type<>(ZenkaiMod.id("fx_stop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FxStop> CODEC = StreamCodec.of(
			(b, p) -> b.writeVarInt(p.id), b -> new FxStop(b.readVarInt()));
		@Override public Type<FxStop> type() { return TYPE; }
	}

	static void register() {
		PayloadTypeRegistry.serverboundPlay().register(Cast.TYPE, Cast.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FxStop.TYPE, FxStop.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Cast.TYPE, (p, ctx) -> Engine.input(ctx.player(), p.spell, p.press));
	}
}
