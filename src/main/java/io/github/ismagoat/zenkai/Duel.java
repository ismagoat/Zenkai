package io.github.ismagoat.zenkai;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * A fight to the death against a keeper: asked for by talking to it, in an arena nobody leaves before one of the two
 * falls. What the player carried is lost with them; the winner finds the scroll in a chest. It is saved with the player,
 * so leaving the game only pauses it.
 */
final class Duel {
	/** level = strength of the keeper; health = its share of life left; max = it already got up once; low = the player was down to half a heart; the rest is where the player comes back. */
	record Saved(String art, int level, float health, boolean won, String dim, double x, double y, double z, boolean max, boolean low) {
		private static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("art").forGetter(Saved::art), Codec.INT.fieldOf("level").forGetter(Saved::level),
			Codec.FLOAT.fieldOf("health").forGetter(Saved::health), Codec.BOOL.fieldOf("won").forGetter(Saved::won), Codec.STRING.fieldOf("dim").forGetter(Saved::dim),
			Codec.DOUBLE.fieldOf("x").forGetter(Saved::x), Codec.DOUBLE.fieldOf("y").forGetter(Saved::y), Codec.DOUBLE.fieldOf("z").forGetter(Saved::z),
			Codec.BOOL.optionalFieldOf("max", false).forGetter(Saved::max), Codec.BOOL.optionalFieldOf("low", false).forGetter(Saved::low)
		).apply(i, Saved::new));

		private Saved fallen() {
			return new Saved(art, level, health, won, dim, x, y, z, max, true);
		}

		private Saved with(float health, boolean won, boolean max) {
			return new Saved(art, level, health, won, dim, x, y, z, max, low);
		}
	}

	/** Not copied on death: dying ends the duel. */
	private static final AttachmentType<Saved> TYPE = AttachmentRegistry.create(ZenkaiMod.id("duel"), b -> b.persistent(Saved.CODEC));
	private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, ZenkaiMod.id("arena"));
	/** Ticks to look at each other before the first blow, then from the victory to the chest. */
	private static final int READY = 70, CHEST = 50;
	/** The scene in which it gets up: at this tick its life starts coming back, at this one it bursts, and the end. */
	static final int RISE = 26, BURST = 72, SCENE = 90;
	/** Mastery of every keeper: it is up to the player to become strong enough. */
	private static final int STRENGTH = 40;
	private static final Map<UUID, Duel> LIVE = new HashMap<>();

	private final ServerPlayer p;
	private final ServerLevel level;
	private final Art art;
	private final int slot;
	private Saved saved;
	private Boss boss;
	private ServerBossEvent bar;
	/** Ticks since the arrival, then since the victory. */
	private int t, inRift;
	/** Whether the keeper has entered the arena, how long it waits to, and how many times it had to come again. */
	private boolean there;
	private int waited, again;
	private boolean won;
	/** Ticks since it fell for the first time, -1 = no scene. */
	private int scene = -1;
	private final int rift = Engine.newFx();

	private Duel(ServerPlayer p, ServerLevel level, Saved saved, int slot) {
		this.p = p;
		this.level = level;
		this.saved = saved;
		this.slot = slot;
		this.art = Art.byId(saved.art);
	}

	static void register() {
		ServerPlayerEvents.JOIN.register(Duel::resume);
		ServerPlayerEvents.LEAVE.register(Duel::pause);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> { for (ServerPlayer p : s.getPlayerList().getPlayers()) pause(p); LIVE.clear(); });
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (e instanceof ServerPlayer p) {
				Duel d = LIVE.get(p.getUUID());
				if (d != null) d.lost();
			} else if (e instanceof Boss b && b.foe != null) {
				Duel d = LIVE.get(b.foe.getUUID());
				if (d != null && d.boss == b) d.victory();
			}
		});
		// the first blow that should kill leaves half a heart, once in a duel: whoever wins from there masters the inversion
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> {
			if (!(e instanceof ServerPlayer p) || src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && !src.is(Engine.VOID_DAMAGE)) return true;
			Duel d = LIVE.get(p.getUUID());
			if (d == null || d.won || d.saved.low) return true;
			d.save(d.saved.fallen());
			p.setHealth(1);
			p.invulnerableTime = 40;
			Domains.effect(p, net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 4);
			Engine.sound(d.level, p.position(), SoundEvents.WARDEN_HEARTBEAT, 4, 0.5F);
			return false;
		});
		// the first time, it gets up again; a command that kills is obeyed
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> {
			if (!(e instanceof Boss b) || b.foe == null || b.max || src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) && !src.is(Engine.VOID_DAMAGE)) return true;
			Duel d = LIVE.get(b.foe.getUUID());
			if (d == null || d.boss != b) return true;
			b.setHealth(1);
			if (d.scene < 0) d.scene = 0;
			return false;
		});
		// the winner is not killed by what the keeper left behind, and nobody is hurt during the scene
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !(e instanceof ServerPlayer p) || !LIVE.containsKey(p.getUUID()) || !LIVE.get(p.getUUID()).won && !scene(p));
		// saved with the arena by a crash or an autosave: the duel makes a new one
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> { if (e instanceof Boss b && b.foe == null && Arena.is(level)) b.discard(); });
	}

	static boolean on(ServerPlayer p) {
		return LIVE.containsKey(p.getUUID());
	}

	/** Both are held while the keeper gets up. */
	static boolean scene(ServerPlayer p) {
		Duel d = LIVE.get(p.getUUID());
		return d != null && d.scene >= 0;
	}

	static boolean fought(Art a) {
		return LIVE.values().stream().anyMatch(d -> d.art == a && !d.won);
	}

	static boolean started(Boss b) {
		Duel d = b.foe == null ? null : LIVE.get(b.foe.getUUID());
		return d != null && d.boss == b && d.t >= READY && d.scene < 0;
	}

	// ---- before ----

	/** Somebody speaks to a keeper: the client shows what it says, and what is at stake. */
	static void meet(ServerPlayer p, Boss b) {
		if (p.isSpectator() || LIVE.containsKey(p.getUUID())) return;
		b.getNavigation().stop();
		if (ServerPlayNetworking.canSend(p, Net.Meet.TYPE)) ServerPlayNetworking.send(p, new Net.Meet(b.getId(), b.art().ordinal(), Progress.owned(p, b.art())));
	}

	/** The player accepted. */
	static void accept(ServerPlayer p, int entity) {
		if (!(p.level().getEntity(entity) instanceof Boss b) || b.foe != null || !b.isAlive() || b.distanceTo(p) > 10) return;
		if (!p.isAlive() || p.isSpectator() || LIVE.containsKey(p.getUUID()) || Arena.is(p.level())) return;
		ServerLevel arena = p.level().getServer().getLevel(Arena.KEY);
		if (arena == null) {
			ZenkaiMod.LOGGER.error("Dimension {} introuvable", Arena.KEY);
			return;
		}
		Vec3 at = p.position();
		Saved s = new Saved(b.art().id, STRENGTH, 1, false, p.level().dimension().identifier().toString(), at.x, at.y, at.z, false, false);
		Engine.fx(p.level(), FxKind.SHOCKWAVE, Engine.newFx(), null, b.position().add(0, 1, 0), Vec3.ZERO, 6, b.art().color, 0, 14);
		b.discard();
		begin(p, arena, s);
	}

	private static void begin(ServerPlayer p, ServerLevel arena, Saved s) {
		int slot = 0;
		while (taken(slot)) slot++;
		Duel d = new Duel(p, arena, s, slot);
		Arena.hold(arena, slot);
		Arena.build(arena, slot, d.art);
		p.stopRiding();
		Vec3 c = Arena.center(slot);
		p.teleportTo(arena, c.x, c.y, c.z + 13, Set.of(), 180, 0, true);
		Engine.move(p, Vec3.ZERO);
		p.resetFallDistance();
		if (!d.call()) return;
		LIVE.put(p.getUUID(), d);
		p.setAttached(TYPE, s);
		d.bar = new ServerBossEvent(UUID.randomUUID(), Boss.name(d.art), color(d.art), BossEvent.BossBarOverlay.NOTCHED_10);
		d.bar.setProgress(s.health);
		d.bar.addPlayer(p);
		title(p, Component.translatable("zenkai.duel.begin"), Boss.name(d.art));
		Engine.sound(arena, p.position(), SoundEvents.RAID_HORN.value(), 60, 1);
	}

	/** The keeper, as strong as it was: it enters as soon as the ground is there for it. */
	private boolean call() {
		Boss b = Boss.TYPE.create(level, EntitySpawnReason.EVENT);
		if (b == null) return false;
		Vec3 c = Arena.center(slot);
		b.setArt(art);
		b.snapTo(c.x, c.y, c.z - 13, 0, 0);
		b.fight(p, saved.level, saved.max);
		b.setHealth(Math.max(1, b.getMaxHealth() * saved.health));
		if (boss != null && boss.ghost != null) Engine.forget(boss.ghost);
		boss = b;
		there = false;
		waited = 0;
		return true;
	}

	private static boolean taken(int slot) {
		return LIVE.values().stream().anyMatch(d -> d.slot == slot);
	}

	private static BossEvent.BossBarColor color(Art a) {
		return switch (a) {
			case INFINI, EAU, AVATAR -> BossEvent.BossBarColor.BLUE;
			case TRANCHANT, FEU, SANG -> BossEvent.BossBarColor.RED;
			case DIGITAL, VENT -> BossEvent.BossBarColor.GREEN;
			case OMBRES -> BossEvent.BossBarColor.PURPLE;
			case END -> BossEvent.BossBarColor.PINK;
			case JUGEMENT, FOUDRE, TERRE, ENERGIE, CLONAGE, DEPLACEMENT, INVERSION, BARRIERE -> BossEvent.BossBarColor.YELLOW;
			case LUMIERE -> BossEvent.BossBarColor.WHITE;
		};
	}

	private static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	// ---- during ----

	static void tick(MinecraftServer server) {
		for (Duel d : new ArrayList<>(LIVE.values())) d.tick();
	}

	private void tick() {
		t++;
		// taken away by a command: the keeper wins
		if (p.level() != level) { giveUp(); return; }
		if (level.getGameTime() % 10 == 0) Arena.hold(level, slot);
		if (!won && !there) {
			t = 0;
			Arena.keep(p);
			if (!Arena.ready(level, boss.position()) && ++waited < 200) return;
			there = true;
			level.addFreshEntity(boss);
		}
		// objects of an old fight come back with their chunk
		if (t == 20 && !won) Arena.clear(level, slot);
		if (!p.isSpectator()) Arena.keep(p);
		// thrown around all the time: only the blows count here
		Engine.data(p).noFall = 10;
		if (won) { after(); return; }
		// erased by a command: there is nobody left to fight
		if (boss.isRemoved()) {
			// put away with the ground under it: it comes again
			if (boss.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK && again++ < 5 && call()) return;
			home();
			return;
		}
		Arena.keep(boss);
		if (scene >= 0) { rise(); return; }
		boss.think(t >= READY);
		if (t < READY && t % 20 == 10) p.sendOverlayMessage(Component.translatable("zenkai.duel.ready", (READY - t) / 20 + 1));
		if (t == READY) {
			p.sendOverlayMessage(Component.translatable("zenkai.duel.fight").withStyle(ChatFormatting.RED));
			Engine.sound(level, boss.position(), SoundEvents.WARDEN_ROAR, 3, 1.3F);
		}
		if (!saved.low && p.isAlive() && p.getHealth() <= 1) save(saved.fallen());
		float health = boss.getHealth() / boss.getMaxHealth();
		bar.setProgress(Math.clamp(health, 0F, 1F));
		if (t % 40 == 0) save(saved.with(health, false, boss.max));
	}

	/** Beaten, it kneels; then its life comes back, twice as long, and everything bursts. */
	private void rise() {
		int k = scene++;
		Vec3 c = Arena.center(slot);
		if (k == 0) {
			Engine.halt(p);
			boss.fall();
			Arena.patch(level, slot, art, 0, -4);
			Arena.patch(level, slot, art, 0, 6);
			boss.teleportTo(c.x, c.y, c.z - 4);
			boss.setYRot(0);
			boss.setYBodyRot(0);
			boss.setYHeadRot(0);
			p.stopFallFlying();
			p.teleportTo(level, c.x, c.y, c.z + 6, Set.of(), 180, 0, true);
			if (ServerPlayNetworking.canSend(p, Net.Scene.TYPE)) ServerPlayNetworking.send(p, new Net.Scene(boss.getId(), art.ordinal(), SCENE));
			Engine.sound(level, boss.position(), SoundEvents.WARDEN_HEARTBEAT, 4, 0.5F);
			save(saved.with(1, false, true));
		}
		boss.getNavigation().stop();
		p.resetFallDistance();
		Vec3 at = boss.position();
		if (k == RISE) {
			boss.setNoGravity(true);
			Engine.fx(level, FxKind.CHARGE, Engine.newFx(), boss.ghost, at, Vec3.ZERO, 1, art.color, 0, BURST - RISE);
			Engine.sound(level, at, SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.6F);
		}
		Engine.move(boss, k >= RISE && k < BURST ? new Vec3(0, 0.035, 0) : k < BURST ? Vec3.ZERO : new Vec3(0, -0.1, 0));
		if (k < RISE && k % 13 == 6) Engine.sound(level, at, SoundEvents.WARDEN_HEARTBEAT, 4, 0.5F);
		if (k >= RISE && k < BURST && (k - RISE) % 9 == 0) {
			Engine.fx(level, FxKind.SHOCKWAVE, Engine.newFx(), null, at.add(0, 0.6, 0), Vec3.ZERO, 3 + (k - RISE) * 0.12F, art.color, 0, 12);
			Engine.sound(level, at, SoundEvents.WARDEN_HEARTBEAT, 4, 0.6F + (k - RISE) * 0.015F);
		}
		if (k >= RISE) boss.setHealth(Math.max(1, boss.getMaxHealth() * Math.min(1, (k - RISE) / (float) (BURST - RISE))));
		if (k == BURST) {
			boss.setNoGravity(false);
			Engine.fx(level, FxKind.BLAST, Engine.newFx(), null, at.add(0, 1, 0), Vec3.ZERO, 7, art.color, 0, 16);
			Engine.fx(level, FxKind.SHOCKWAVE, Engine.newFx(), null, at.add(0, 1, 0), Vec3.ZERO, 26, art.color, 0, 20);
			Engine.fx(level, FxKind.QUAKE, Engine.newFx(), null, Vec3.atBottomCenterOf(BlockPos.containing(c.x, c.y, c.z - 4)), Vec3.ZERO, 14, art.color, 0, 60);
			Engine.sound(level, at, SoundEvents.ENDER_DRAGON_GROWL, 4, 0.7F);
			Engine.sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 4, 0.6F);
		}
		bar.setProgress(Math.clamp(boss.getHealth() / boss.getMaxHealth(), 0F, 1F));
		if (k < SCENE) return;
		scene = -1;
		boss.setHealth(boss.getMaxHealth());
	}

	private void save(Saved s) {
		saved = s;
		p.setAttached(TYPE, s);
	}

	// ---- after ----

	private void victory() {
		won = true;
		t = 0;
		save(saved.with(0, true, true));
		if (saved.low) Progress.invert(p);
		Fists.cancel(boss);
		Wild.beaten(level.getServer(), art, saved);
		bar.removeAllPlayers();
		Engine.forget(boss.ghost);
		p.clearFire();
		Engine.fx(level, FxKind.SHOCKWAVE, Engine.newFx(), null, boss.position().add(0, 1, 0), Vec3.ZERO, 24, art.color, 0, 24);
		Engine.sound(level, boss.position(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 4, 1);
		title(p, Component.translatable("zenkai.duel.won").withColor(art.color & 0xFFFFFF), Boss.name(art));
	}

	private Vec3 rift() {
		return Arena.center(slot).add(0, 0, 9);
	}

	private void after() {
		if (t == CHEST) chest();
		if (t < CHEST) return;
		Vec3 at = rift();
		if (t % 40 == CHEST % 40) Engine.fx(level, FxKind.RIFT, rift, null, at, Vec3.ZERO, 1, art.color, t % 1000, t % 1000 + 60);
		if (t == CHEST + 60) p.sendSystemMessage(Component.translatable("zenkai.duel.rift"));
		inRift = p.position().distanceTo(at) < 1.3 ? inRift + 1 : 0;
		if (inRift >= 15) home();
	}

	private void chest() {
		Vec3 c = Arena.center(slot);
		Arena.patch(level, slot, art, 0, 0);
		Arena.patch(level, slot, art, 0, 9);
		if (p.position().distanceTo(c) < 1.2) p.teleportTo(c.x, c.y, c.z + 2);
		BlockPos pos = BlockPos.containing(c);
		level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, net.minecraft.core.Direction.SOUTH), Block.UPDATE_ALL);
		if (level.getBlockEntity(pos) instanceof ChestBlockEntity box) {
			LootTable table = level.getServer().reloadableRegistries().getLootTable(LOOT);
			LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, c).create(LootContextParamSets.CHEST);
			// a harder fight is worth more
			List<ItemStack> loot = new ArrayList<>();
			for (int i = 0; i < 1 + saved.level / 20; i++) loot.addAll(table.getRandomItems(params));
			int[] places = {4, 12, 14, 22, 3, 5, 21, 23, 11, 15, 2, 6, 20, 24, 10, 16, 1, 7, 19, 25, 9, 17, 0, 8, 18, 26};
			for (int i = 0; i < Math.min(loot.size(), places.length); i++) box.setItem(places[i], loot.get(i));
			box.setItem(13, new ItemStack(ScrollItem.ALL.get(art)));
			box.setChanged();
		}
		Engine.fx(level, FxKind.SUMMON, Engine.newFx(), null, c, Vec3.ZERO, 2, art.color, 0, 40);
		Engine.sound(level, c, SoundEvents.TOTEM_USE, 1.5F, 1.2F);
	}

	private void home() {
		close();
		home(p, saved);
	}

	private static void home(ServerPlayer p, Saved s) {
		p.removeAttached(TYPE);
		ServerLevel to = p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(s.dim)));
		if (to == null) to = p.level().getServer().overworld();
		p.teleportTo(to, s.x, s.y, s.z, Set.of(), p.getYRot(), 0, true);
		p.resetFallDistance();
		Engine.data(p).noFall = 60;
		Engine.fx(to, FxKind.SHOCKWAVE, Engine.newFx(), null, p.position().add(0, 1, 0), Vec3.ZERO, 3, -1, 0, 12);
		Engine.sound(to, p.position(), SoundEvents.ENDERMAN_TELEPORT, 1, 0.8F);
	}

	/** The arena keeps what the dead carried, even if the world lets them keep it elsewhere: that was the deal. */
	private void lost() {
		p.getInventory().clearContent();
		p.sendSystemMessage(Component.translatable(won ? "zenkai.duel.gone" : "zenkai.duel.lost", Boss.name(art)).withStyle(ChatFormatting.RED));
		giveUp();
	}

	/** The keeper goes back where it was met. */
	private void giveUp() {
		boolean back = !won;
		close();
		p.removeAttached(TYPE);
		if (!back) return;
		// one that has a place of its own is there again when somebody comes
		if (Wild.home(level.getServer(), art, saved)) return;
		ServerLevel to = level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(saved.dim)));
		if (to != null) appear(to, new Vec3(saved.x, saved.y, saved.z), art);
	}

	private void close() {
		LIVE.remove(p.getUUID());
		Fists.cancel(boss);
		bar.removeAllPlayers();
		Engine.stopFx(level, rift);
		if (boss.ghost != null) Engine.forget(boss.ghost);
		if (!boss.isRemoved()) boss.discard();
		Arena.clear(level, slot);
	}

	static Boss appear(ServerLevel level, Vec3 at, Art a) {
		level.getChunkAt(BlockPos.containing(at));
		Boss b = Boss.TYPE.create(level, EntitySpawnReason.EVENT);
		if (b == null) return null;
		b.setArt(a);
		b.snapTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
		level.addFreshEntity(b);
		return b;
	}

	// ---- leaving the game ----

	private static void pause(ServerPlayer p) {
		Duel d = LIVE.get(p.getUUID());
		if (d == null) return;
		if (d.won) {
			// what is still in the chest comes along: nothing is waiting there any more
			if (d.t < CHEST) d.chest();
			if (d.level.getBlockEntity(BlockPos.containing(Arena.center(d.slot))) instanceof ChestBlockEntity box) {
				for (int i = 13, n = 0; n < box.getContainerSize(); n++, i = (i + 1) % box.getContainerSize()) p.getInventory().add(box.removeItemNoUpdate(i));
			}
		} else if (d.p.isAlive()) d.save(d.saved.with(Math.max(0.01F, d.scene >= 0 ? 1 : d.boss.getHealth() / d.boss.getMaxHealth()), false, d.boss.max));
		d.close();
	}

	private static void resume(ServerPlayer p) {
		Saved s = p.getAttached(TYPE);
		if (s == null) {
			// nothing to do in an arena without a duel
			if (Arena.is(p.level()) && p.isAlive()) p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
			return;
		}
		ServerLevel arena = p.level().getServer().getLevel(Arena.KEY);
		if (s.won || arena == null || !p.isAlive() || Art.byId(s.art) == null) home(p, s);
		else begin(p, arena, s);
	}
}
