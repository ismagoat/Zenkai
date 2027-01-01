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

	/** Client → server: where the crosshair points when it is not where the body looks (b = null), or both ends of a drawn cut. */
	public record Aim(Vec3 a, Vec3 b) implements CustomPacketPayload {
		public static final Type<Aim> TYPE = new Type<>(ZenkaiMod.id("aim"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Aim> CODEC = StreamCodec.of(
			(b, p) -> { b.writeBoolean(p.b != null); write(b, p.a); if (p.b != null) write(b, p.b); },
			b -> { boolean cut = b.readBoolean(); Vec3 a = read(b); return new Aim(a, cut ? read(b) : null); });
		@Override public Type<Aim> type() { return TYPE; }
	}

	private static void write(RegistryFriendlyByteBuf b, Vec3 v) {
		b.writeFloat((float) v.x); b.writeFloat((float) v.y); b.writeFloat((float) v.z);
	}

	private static Vec3 read(RegistryFriendlyByteBuf b) {
		return new Vec3(b.readFloat(), b.readFloat(), b.readFloat());
	}

	/**
	 * Server → client: own energy, charge of the attack being held (-1 = none, 0 to 1 = power, 1 to 2 = destruction), toggles, mastery and cooldowns. magic: general level, 0 = closed chakras.
	 * art: that of the last technique (-1 = none); levels: mastery of each art, 0 = not learned; next: percent of the way to the next level; open: everything is unlocked.
	 */
	public record State(float energy, float max, float charge, int flags, int art, int[] levels, int[] next, boolean open, int magic, int magicNext, int[] cooldowns) implements CustomPacketPayload {
		public static final Type<State> TYPE = new Type<>(ZenkaiMod.id("state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
			(b, p) -> { b.writeFloat(p.energy); b.writeFloat(p.max); b.writeFloat(p.charge); b.writeVarInt(p.flags);
				b.writeVarInt(p.art + 1); b.writeVarIntArray(p.levels); b.writeVarIntArray(p.next); b.writeBoolean(p.open); b.writeVarInt(p.magic); b.writeVarInt(p.magicNext); b.writeVarIntArray(p.cooldowns); },
			b -> new State(b.readFloat(), b.readFloat(), b.readFloat(), b.readVarInt(), b.readVarInt() - 1, b.readVarIntArray(64), b.readVarIntArray(64), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarIntArray(256)));
		@Override public Type<State> type() { return TYPE; }
	}

	/** Server → client: start (or refresh, same id) an effect. dir is a speed in blocks per tick for moving effects; side is only used by cuts. */
	public record Fx(int kind, int id, int owner, Vec3 pos, Vec3 dir, Vec3 side, float size, int color, int age, int duration) implements CustomPacketPayload {
		public static final Type<Fx> TYPE = new Type<>(ZenkaiMod.id("fx"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Fx> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.kind); b.writeVarInt(p.id); b.writeVarInt(p.owner);
			b.writeDouble(p.pos.x); b.writeDouble(p.pos.y); b.writeDouble(p.pos.z);
			write(b, p.dir); write(b, p.side);
			b.writeFloat(p.size); b.writeInt(p.color); b.writeVarInt(p.age); b.writeVarInt(p.duration);
		}, b -> new Fx(b.readVarInt(), b.readVarInt(), b.readVarInt(),
			new Vec3(b.readDouble(), b.readDouble(), b.readDouble()),
			read(b), read(b), b.readFloat(), b.readInt(), b.readVarInt(), b.readVarInt()));
		@Override public Type<Fx> type() { return TYPE; }
	}

	public record FxStop(int id) implements CustomPacketPayload {
		public static final Type<FxStop> TYPE = new Type<>(ZenkaiMod.id("fx_stop"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FxStop> CODEC = StreamCodec.of(
			(b, p) -> b.writeVarInt(p.id), b -> new FxStop(b.readVarInt()));
		@Override public Type<FxStop> type() { return TYPE; }
	}

	/** Server → client: a keeper is listening. known = the player already has its art. */
	public record Meet(int entity, int art, boolean known) implements CustomPacketPayload {
		public static final Type<Meet> TYPE = new Type<>(ZenkaiMod.id("meet"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Meet> CODEC = StreamCodec.of(
			(b, p) -> { b.writeVarInt(p.entity); b.writeVarInt(p.art); b.writeBoolean(p.known); }, b -> new Meet(b.readVarInt(), b.readVarInt(), b.readBoolean()));
		@Override public Type<Meet> type() { return TYPE; }
	}

	/** Server → client: this keeper gets up again; the camera turns around it for that long. */
	public record Scene(int entity, int art, int ticks) implements CustomPacketPayload {
		public static final Type<Scene> TYPE = new Type<>(ZenkaiMod.id("scene"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Scene> CODEC = StreamCodec.of(
			(b, p) -> { b.writeVarInt(p.entity); b.writeVarInt(p.art); b.writeVarInt(p.ticks); }, b -> new Scene(b.readVarInt(), b.readVarInt(), b.readVarInt()));
		@Override public Type<Scene> type() { return TYPE; }
	}

	/** Server → client: there is no room for this art; each way is a set of arts to forget (see Choice). */
	public record Choose(int art, int[] ways) implements CustomPacketPayload {
		public static final Type<Choose> TYPE = new Type<>(ZenkaiMod.id("choose"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Choose> CODEC = StreamCodec.of(
			(b, p) -> { b.writeVarInt(p.art); b.writeVarIntArray(p.ways); }, b -> new Choose(b.readVarInt(), b.readVarIntArray(16)));
		@Override public Type<Choose> type() { return TYPE; }
	}

	/** Client → server: the way that was picked. */
	public record Forget(int art, int way) implements CustomPacketPayload {
		public static final Type<Forget> TYPE = new Type<>(ZenkaiMod.id("forget"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Forget> CODEC = StreamCodec.of(
			(b, p) -> { b.writeVarInt(p.art); b.writeVarInt(p.way); }, b -> new Forget(b.readVarInt(), b.readVarInt()));
		@Override public Type<Forget> type() { return TYPE; }
	}

	/** Client → server: the player accepts the duel. */
	public record Accept(int entity) implements CustomPacketPayload {
		public static final Type<Accept> TYPE = new Type<>(ZenkaiMod.id("accept"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Accept> CODEC = StreamCodec.of((b, p) -> b.writeVarInt(p.entity), b -> new Accept(b.readVarInt()));
		@Override public Type<Accept> type() { return TYPE; }
	}

	/** Client → server: close combat (see Fists.input). */
	public record Fist(int action, int arg) implements CustomPacketPayload {
		public static final Type<Fist> TYPE = new Type<>(ZenkaiMod.id("fist"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Fist> CODEC = StreamCodec.of(
			(b, p) -> { b.writeVarInt(p.action); b.writeVarInt(p.arg); }, b -> new Fist(b.readVarInt(), b.readVarInt()));
		@Override public Type<Fist> type() { return TYPE; }
	}

	/** Server → client: somebody makes a gesture (-1 = stops it). chain: where a player now is in the chain (see Fists.follow), 8 more after a sweep. */
	public record Anim(int entity, int hit, int ticks, int chain) implements CustomPacketPayload {
		public static final Type<Anim> TYPE = new Type<>(ZenkaiMod.id("anim"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Anim> CODEC = StreamCodec.of(
			(b, p) -> { b.writeVarInt(p.entity); b.writeVarInt(p.hit + 1); b.writeVarInt(p.ticks); b.writeVarInt(p.chain); }, b -> new Anim(b.readVarInt(), b.readVarInt() - 1, b.readVarInt(), b.readVarInt()));
		@Override public Type<Anim> type() { return TYPE; }
	}

	/** Server → client: the techniques whose hand signs this player has read. */
	public record Known(int[] spells) implements CustomPacketPayload {
		public static final Type<Known> TYPE = new Type<>(ZenkaiMod.id("known"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Known> CODEC = StreamCodec.of((b, p) -> b.writeVarIntArray(p.spells), b -> new Known(b.readVarIntArray(256)));
		@Override public Type<Known> type() { return TYPE; }
	}

	/** Server → client: opens the page of a grimoire. */
	public record Page(int spell) implements CustomPacketPayload {
		public static final Type<Page> TYPE = new Type<>(ZenkaiMod.id("page"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Page> CODEC = StreamCodec.of((b, p) -> b.writeVarInt(p.spell), b -> new Page(b.readVarInt()));
		@Override public Type<Page> type() { return TYPE; }
	}

	static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Known.TYPE, Known.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Page.TYPE, Page.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Fist.TYPE, Fist.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Anim.TYPE, Anim.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Fist.TYPE, (p, ctx) -> Fists.input(ctx.player(), p.action, p.arg));
		PayloadTypeRegistry.clientboundPlay().register(Scene.TYPE, Scene.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Choose.TYPE, Choose.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Forget.TYPE, Forget.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Forget.TYPE, (p, ctx) -> Choice.answer(ctx.player(), p.art, p.way));
		PayloadTypeRegistry.serverboundPlay().register(Accept.TYPE, Accept.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Meet.TYPE, Meet.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Accept.TYPE, (p, ctx) -> Duel.accept(ctx.player(), p.entity));
		PayloadTypeRegistry.serverboundPlay().register(Cast.TYPE, Cast.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Aim.TYPE, Aim.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(State.TYPE, State.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Fx.TYPE, Fx.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(FxStop.TYPE, FxStop.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Cast.TYPE, (p, ctx) -> Engine.input(ctx.player(), p.spell, p.press));
		ServerPlayNetworking.registerGlobalReceiver(Aim.TYPE, (p, ctx) -> Engine.aim(ctx.player(), p.a, p.b));
	}
}
