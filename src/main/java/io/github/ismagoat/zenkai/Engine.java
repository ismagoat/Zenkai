package io.github.ismagoat.zenkai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Server side: energy, cooldowns, toggles, running spells, and the helpers the spells are built with. */
public final class Engine {
	public static final int FLAG_INFINITY = 1, FLAG_CHARGING = 8, FLAG_CLEAVE = 16, FLAG_GUARD = 32,
		FLAG_DODGE = 64, FLAG_MIRROR = 128, FLAG_DEFENSE = 256, FLAG_MATRIX = 512, FLAG_FLOW = 1024, FLAG_GRAB = 2048, FLAG_FISTS = 4096, FLAG_SHELL = 8192, FLAG_CREST = 16384;
	/** Ticks to refill the energy at rest, then with the charge key, and the exhaustion of such a refill (4 = one food point). */
	static final float MEND = 15, REST = 1200, FOCUS = 120, HUNGER = 12;
	/** Energy burnt by the guard for each health point it saves. */
	private static final float GUARD_COST = 6;
	/** Energy Infinity burns to stop a keeper. */
	private static final float STOP_COST = 60;
	static final String CLONE_TAG = "zenkai_clone";
	static final ResourceKey<DamageType> SPELL_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ZenkaiMod.id("spell"));
	/** The void: armour does not help, and neither does a totem when a player wields it. */
	static final ResourceKey<DamageType> VOID_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ZenkaiMod.id("void"));
	/** Why somebody may fly. */
	static final int FLY_MATRIX = 2;

	/** Per player, not saved: everybody starts a session with full energy and no toggle. What is saved is in Progress. */
	public static final class Data {
		public float energy = Config.maxEnergy;
		public final int[] cooldowns = new int[Spell.ALL.length];
		boolean charging, infinity, gaveFlight, guard;
		/** Close combat (see Fists): charged fists, a gesture waiting for the end of the current one, the guard key, and whether the chain went through a sweep. */
		boolean fists, queued, bracing, swept;
		/** Place in the chain, black flashes in a row, ticks before the next roll, and when the last gesture was made. */
		int chain, streak, roll, struck;
		int cleave, holdTicks, charge, noFall;
		/** Direction of the crosshair, when the client says it is not that of the body, and when it said so. */
		private Vec3 aim;
		private int aimed;
		/** Both ends of the cut being drawn, as directions; null = none. */
		Vec3[] stroke;
		/** A cut that waits for a second one, for how long, and its picture. */
		Charged.Cut first;
		/** The blue being led, and its speed; null = none. */
		Vec3 orb, orbSpeed = Vec3.ZERO;
		int waiting, waitFx;
		/** The book of knowledge is in the hotbar. */
		boolean book;
		Spell holding;
		/** Art of the last technique used. */
		Art style;
		int holdFx, chargeFx, infinityFx, fistsFx, cleaveFx, guardFx, dodgeFx, mirrorFx, defenseFx;
		/** Ticks left of what End and Judgement cast on their master, and the anger of the defence, 0 to 3. */
		int dodge, mirror, defense, anger;
		/** Blows received during the mirror, to give back. */
		final Map<LivingEntity, Float> owed = new HashMap<>();
		/** Whoever tried to hurt this player: guilty before the court. */
		final Set<UUID> foes = new HashSet<>();
		/** What was killed lately and where, for the extraction of shadows. */
		final List<Servants.Corpse> corpses = new ArrayList<>();
		/** What some domains give their master: free techniques, the powers of the matrix, nobody can touch. */
		boolean flow, matrix, untouchable;
		/** Prey of the manipulation, and whether to throw it. */
		LivingEntity grab;
		boolean thrown;
		/** Sentence of a requiem waiting to fall. */
		Runnable requiem;
		/** Barrier around the body, blood hardened around it (ticks left), and their pictures. */
		boolean shell;
		int crest, shellFx, crestFx;
		/** The last five seconds, the oldest first. */
		final java.util.ArrayDeque<Inverse.Past> past = new java.util.ArrayDeque<>();
		private int fly;
		/** Speed the light gives, already applied. */
		private float swift;
		/** Armour the earth gives, already applied. */
		private float rock;
		/** Last firm ground, for whoever walks the void. */
		private Vec3 ground;
		private ServerLevel groundLevel;
		/** Fire heals its avatar, but not at every tick. */
		private int warmed;
		final List<Entity> frozen = new ArrayList<>();
	}

	/** A spell that lasts. body returns false to stop early; end always runs once. */
	private static final class Task {
		ServerLevel level;
		ServerPlayer caster;
		/** What it is part of. */
		Spell by;
		int t, duration;
		IntPredicate body;
		Runnable end;
	}

	private static final Map<UUID, Data> DATA = new HashMap<>();
	private static List<Task> tasks = new ArrayList<>();
	private static int nextFx = 1;
	/** The technique at work: its art gives the strength of a blow and learns from it. A lasting technique keeps it (see run). */
	private static Spell acting;
	private static boolean halted, bleeding;

	private Engine() {}

	public static Data data(Player p) {
		return DATA.computeIfAbsent(p.getUUID(), u -> new Data());
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Engine::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			for (Task task : tasks) end(task);
			tasks.clear();
			Fists.clear();
			Brawler.clear();
			Blood.clear();
			Barrier.clear();
			Doors.clear();
			Inverse.clear();
			for (ServerPlayer p : s.getPlayerList().getPlayers()) reset(p);
			DATA.clear();
		});
		ServerPlayerEvents.LEAVE.register(p -> { reset(p); Doors.forget(p); DATA.remove(p.getUUID()); });
		ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> {
			if (!alive) DATA.remove(p.getUUID());
			else {
				data(p).swift = 0;
				data(p).rock = 0;
			}
			Away.restore(p);
		});
		// whoever left during an astral journey comes back where it started
		ServerPlayerEvents.JOIN.register(Away::restore);
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> {
			if (e instanceof ServerPlayer p) reset(p);
			else killed(e, src);
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((e, src, amount) -> Servants.allowDeath(e));
		ServerLivingEntityEvents.AFTER_DAMAGE.register(Engine::hurt);
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(Engine::allowDamage);
		// clones saved with the world by a crash or an autosave must not come back
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e.entityTags().contains(CLONE_TAG) && !Spells.LIVE_CLONES.contains(e.getUUID())) e.discard();
			if (e.entityTags().contains(Servants.TAG) && Servants.of(e) == null) e.discard();
		});
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			if (player instanceof ServerPlayer p && !p.isSpectator() && target instanceof LivingEntity t && canHit(p, t)) {
				// charged fists have their own gestures
				if (data(p).fists && p.getMainHandItem().isEmpty()) return InteractionResult.FAIL;
				touched(p, t);
			}
			return InteractionResult.PASS;
		});
	}

	/** A blow landed: what the hand was armed with goes off. */
	static void touched(ServerPlayer p, LivingEntity t) {
		Data d = data(p);
		if (d.cleave > 0) touch(p, d, t);
		if (d.matrix) with(Spell.DOMAIN_MATRIX, () -> Digital.delete(p, t));
	}

	static void with(Spell s, Runnable r) {
		Spell before = acting;
		acting = s;
		try { r.run(); }
		finally { acting = before; }
	}

	// ---- input ----

	static void input(ServerPlayer p, int spell, boolean press) {
		Data d = data(p);
		if (Duel.scene(p)) return;
		if (spell < 0) {
			d.charging = press && usable(p) && Magic.level(p) >= Magic.FISTS;
			if (!d.charging) stopFx(p.level(), d.chargeFx);
			return;
		}
		if (spell >= Spell.ALL.length) return;
		Spell s = Spell.ALL[spell];
		if (!press) {
			if (d.holding == s) release(p, d);
			return;
		}
		// a second press throws the prey
		if (s == Spell.MANIPULATE && d.grab != null) { d.thrown = true; return; }
		if (!usable(p) || d.holding != null) return;
		// turning a toggle off is free
		if (s == Spell.INFINITY && d.infinity) { infinity(p, false); return; }
		if (s == Spell.BARRIER && d.shell) { Barrier.shell(p, false); return; }
		if (!Progress.knows(p, s)) {
			if (!Magic.awake(p)) p.sendOverlayMessage(Component.translatable("zenkai.closed"));
			else if (Progress.artOf(p) == null) p.sendOverlayMessage(Component.translatable("zenkai.no_art"));
			else if (s.last() && Progress.level(p, s.art) >= s.level) p.sendOverlayMessage(Component.translatable("zenkai.magic.needs", Magic.DOMAIN));
			else if (s.inverted() && Progress.level(p, s.art) >= s.level) p.sendOverlayMessage(Component.translatable("zenkai.no_inversion"));
			else if (Progress.learned(p, s.art)) p.sendOverlayMessage(Component.translatable("zenkai.locked", s.level));
			else p.sendOverlayMessage(Component.translatable("zenkai.unknown", Component.translatable("zenkai.art." + s.art.id)));
			return;
		}
		if (d.cooldowns[spell] > 0 && !(s == Spell.DISMANTLE && d.first != null)) return;
		// one cataclysm at a time
		if (s == Spell.DOMAIN_CATACLYSM && Domains.open(p, s)) return;
		if (s != Spell.CHEAT && !s.domain() && Domains.silenced(p)) {
			p.sendOverlayMessage(Component.translatable("zenkai.silenced"));
			return;
		}
		if (s.blood() > 0 && !free(p) && p.getHealth() <= Blood.price(s, 0) + 1) {
			p.sendOverlayMessage(Component.translatable("zenkai.no_blood"));
			return;
		}
		if (!pay(p, s.startCost() * Progress.thrift(p, s))) {
			p.sendOverlayMessage(Component.translatable("zenkai.no_energy"));
			return;
		}
		Progress.used(p, s.art);
		if (s.charge > 0) {
			d.holding = s;
			d.holdTicks = 0;
			d.charge = 0;
			d.stroke = null;
			d.holdFx = newFx();
			d.orb = null;
		} else {
			cooldown(p, s, 1);
			Blood.pay(p, s.blood());
			with(s, () -> Spells.cast(p, s, d));
		}
	}

	/** The crosshair, or a drawn cut. The body turns too: that is what the others see. */
	static void aim(ServerPlayer p, Vec3 a, Vec3 b) {
		Data d = data(p);
		if (!direction(a)) return;
		a = a.normalize();
		if (b != null) {
			if (d.holding == Spell.DISMANTLE && direction(b) && a.dot(b.normalize()) > -0.5) d.stroke = new Vec3[] {a, b.normalize()};
			return;
		}
		d.aim = a;
		d.aimed = p.tickCount;
		p.setYRot((float) Math.toDegrees(Math.atan2(-a.x, a.z)));
		p.setXRot((float) -Math.toDegrees(Math.atan2(a.y, a.horizontalDistance())));
		p.setYHeadRot(p.getYRot());
	}

	private static boolean direction(Vec3 v) {
		double l = v.lengthSqr();
		return l > 0.5 && l < 2; // false for NaN too
	}

	/** Where the player aims: use this rather than getLookAngle, which is only the body. */
	static Vec3 look(ServerPlayer p) {
		if (p instanceof Ghost g) return g.aim;
		Data d = data(p);
		return d.aim != null && p.tickCount - d.aimed >= 0 && p.tickCount - d.aimed <= 6 ? d.aim : p.getLookAngle();
	}

	/** Cleave: the armed hand touched somebody. */
	private static void touch(ServerPlayer p, Data d, LivingEntity t) {
		d.cleave = 0;
		stopFx(p.level(), d.cleaveFx);
		with(Spell.CLEAVE, () -> Spells.cleave(p, t));
	}

	static void release(ServerPlayer p, Data d) {
		Spell s = d.holding;
		d.holding = null;
		stopFx(p.level(), d.holdFx);
		if (!p.isAlive()) return;
		float c = s.power(d.charge);
		cooldown(p, s, 0.25F + 0.75F * c);
		Blood.pay(p, Blood.price(s, c));
		with(s, () -> Charged.release(p, s, c, s.ruin(d.charge) * Progress.ruin(p, s)));
	}

	private static void cooldown(ServerPlayer p, Spell s, float part) {
		// making the signs already takes its time: only the energy limits the elements
		if (Signs.of(s) != null) return;
		int ticks = Math.round(s.cooldown * part * Progress.wait(Progress.level(p, s.art)));
		data(p).cooldowns[s.ordinal()] = free(p) ? Math.min(ticks, 10) : ticks;
	}

	private static boolean usable(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !p.isSleeping();
	}

	static boolean free(ServerPlayer p) {
		return Config.infiniteEnergy || p.isCreative() || data(p).flow;
	}

	static boolean pay(ServerPlayer p, float cost) {
		if (free(p)) return true;
		Data d = data(p);
		if (d.energy < cost) return false;
		d.energy -= cost;
		return true;
	}

	static void giveEnergy(ServerPlayer p, float amount) {
		Data d = data(p);
		d.energy = Math.min(Progress.maxEnergy(p), d.energy + amount);
	}

	/** The technique found nothing to act on: as if it had not been cast. */
	static void refund(ServerPlayer p, Spell s) {
		refund(p, s, "no_target");
	}

	static void refund(ServerPlayer p, Spell s, String why) {
		giveEnergy(p, s.cost * Progress.thrift(p, s));
		if (s.blood() > 0 && !free(p)) p.heal(s.blood());
		data(p).cooldowns[s.ordinal()] = 0;
		p.sendOverlayMessage(Component.translatable("zenkai." + why));
	}

	// ---- tick ----

	private static void tick(MinecraftServer server) {
		for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) tickPlayer(p);
		Duel.tick(server);
		Wild.tick(server);
		Brawler.tick(server);
		Doors.tick(server);
		List<Task> running = tasks;
		tasks = new ArrayList<>();
		for (Task k : running) {
			acting = k.by;
			boolean go = k.caster.isAlive() && !k.caster.isRemoved() && k.caster.level() == k.level && k.t < k.duration;
			if (go) go = k.body.test(k.t++);
			if (go) tasks.add(k);
			else end(k);
		}
		acting = null;
	}

	private static void end(Task k) {
		if (k.end != null) k.end.run();
	}

	private static void tickPlayer(ServerPlayer p) {
		Data d = data(p);
		for (int i = 0; i < d.cooldowns.length; i++) if (d.cooldowns[i] > 0) d.cooldowns[i]--;
		if (d.noFall > 0) d.noFall--;
		d.book = BookItem.held(p);
		if (p.isAlive()) {
			// changing game mode or art takes away what is no longer mastered
			if (d.infinity && !Progress.knows(p, Spell.INFINITY)) infinity(p, false);
			if (d.holding != null && !Progress.knows(p, d.holding)) {
				d.holding = null;
				stopFx(p.level(), d.holdFx);
			}
			// the body feeds the energy: a slow return on its own, a fast one that makes hungry, nothing on an empty stomach
			float max = Progress.maxEnergy(p), regen = 0;
			boolean fed = free(p) || p.getFoodData().getFoodLevel() > 6;
			if (fed) regen = max / REST * (!Progress.has(p, Art.FOUDRE) ? 1 : Progress.perk(p, Art.FOUDRE, 35) ? 3 : 2);
			else if (d.charging) {
				d.charging = false;
				p.sendOverlayMessage(Component.translatable("zenkai.hungry"));
			}
			if (d.charging) {
				if (!usable(p)) d.charging = false;
				regen += max / FOCUS;
				if (!free(p) && d.energy < max && !(Progress.has(p, Art.FOUDRE) && Progress.perk(p, Art.FOUDRE, 35))) p.causeFoodExhaustion(HUNGER / FOCUS);
				if (p.tickCount % 10 == 0 || d.chargeFx == 0) {
					if (d.chargeFx == 0) d.chargeFx = newFx();
					fx(p.level(), FxKind.CHARGE, d.chargeFx, p, p.position(), Vec3.ZERO, 1, 0xFF6FB6FF, p.tickCount % 1000, p.tickCount % 1000 + 14);
				}
				if (p.tickCount % 12 == 0) sound(p.level(), p.position(), SoundEvents.BEACON_AMBIENT, 1, 1.7F);
			} else if (d.chargeFx != 0) {
				stopFx(p.level(), d.chargeFx);
				d.chargeFx = 0;
			}
			// a body full of energy closes its wounds with it
			float heal = Magic.mend(Magic.level(p));
			if (heal > 0 && p.tickCount % 20 == 0 && p.isAlive() && p.getHealth() < p.getMaxHealth() && d.energy > max * 0.05F && pay(p, heal * MEND)) p.heal(heal);
			d.energy = free(p) ? max : Math.min(max, d.energy + regen * Config.regen);

			if (d.infinity) {
				if (!pay(p, 1.3F * Progress.thrift(p, Spell.INFINITY))) infinity(p, false);
				else tickInfinity(p, d);
			}
			if (d.cleave > 0) {
				if (--d.cleave % 10 == 0) fx(p.level(), FxKind.CLEAVE_READY, d.cleaveFx, p, p.position(), Vec3.ZERO, 1, Spell.CLEAVE.color, 0, 14);
				// a mere touch is enough, but it never starts a fight with a peaceful animal
				for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(0.25), t -> canHit(p, t)
					&& (hostile(t) || p.getLastHurtMob() == t || p.getLastHurtByMob() == t))) {
					touch(p, d, t);
					break;
				}
			}
			Charged.waiting(p, d);
			Fists.tick(p, d);
			tickGuard(p, d);
			passive(p, d);
			Judgement.tick(p, d);
			if (d.dodge > 0 && --d.dodge == 0) stopFx(p.level(), d.dodgeFx);
			Barrier.tick(p, d);
			if (d.crest > 0 && --d.crest == 0) stopFx(p.level(), d.crestFx);
			Inverse.remember(p, d);
			if (d.holding != null) {
				if (!usable(p)) release(p, d);
				else {
					Spell s = d.holding;
					// short of energy, the charge simply stops growing
					int limit = Progress.ruin(p, s) > 0 ? s.fullCharge() : s.charge;
					if (d.charge < limit && pay(p, s.chargeCost(d.charge) * Progress.thrift(p, s))) {
						d.charge++;
						if (d.charge == s.charge) sound(p.level(), p.position(), SoundEvents.BEACON_POWER_SELECT, 1.5F, 1.8F);
						if (d.charge == s.charge + Spell.PAUSE) sound(p.level(), p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.5F);
						if (d.charge == s.fullCharge()) sound(p.level(), p.position(), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 2, 0.5F);
					}
					Charged.hold(p, s, d.holdFx, s.power(d.charge) + s.ruin(d.charge), d.holdTicks++);
					// a full blue is kept as long as there is energy to feed it
					if (s == Spell.BLUE && d.charge >= limit && !pay(p, 1.5F * Progress.thrift(p, s))) release(p, d);
				}
			}
		}
		if (p.tickCount % 2 == 0) {
			int flags = (d.infinity ? FLAG_INFINITY : 0) | (d.fists ? FLAG_FISTS : 0) | (d.charging ? FLAG_CHARGING : 0)
				| (d.cleave > 0 ? FLAG_CLEAVE : 0) | (d.guard ? FLAG_GUARD : 0)
				| (d.dodge > 0 ? FLAG_DODGE : 0) | (d.mirror > 0 ? FLAG_MIRROR : 0) | (d.defense > 0 ? FLAG_DEFENSE : 0)
				| (d.matrix ? FLAG_MATRIX : 0) | (d.flow ? FLAG_FLOW : 0) | (d.grab != null ? FLAG_GRAB : 0)
				| (d.shell ? FLAG_SHELL : 0) | (d.crest > 0 ? FLAG_CREST : 0);
			int[] levels = new int[Art.ALL.length], next = new int[Art.ALL.length];
			for (Art a : Art.ALL) {
				levels[a.ordinal()] = Progress.level(p, a);
				next[a.ordinal()] = Math.round(100 * Progress.next(p, a));
			}
			send(p, new Net.State(d.energy, Progress.maxEnergy(p), d.holding == null ? -1 : d.holding.power(d.charge) + d.holding.ruin(d.charge), flags,
				Progress.style(p) == null ? -1 : Progress.style(p).ordinal(), levels, next, Progress.open(p),
				Magic.level(p), Math.round(100 * Magic.next(p)), d.cooldowns.clone()));
		}
	}

	/** What a keeper keeps up: the same as a player, without the hunger nor the keys. */
	static void toggles(Ghost g, Data d) {
		if (d.infinity) tickInfinity(g, d);
		Judgement.tick(g, d);
		if (d.dodge > 0 && --d.dodge == 0) stopFx(g.level(), d.dodgeFx);
		if (d.crest > 0 && --d.crest == 0) stopFx(g.level(), d.crestFx);
	}

	/** The keeper is gone. */
	static void forget(Ghost g) {
		reset(g);
		DATA.remove(g.getUUID());
	}

	/** Whether what is happening is the sure hit of a domain. */
	static boolean inDomain() {
		return acting != null && acting.domain();
	}

	static void reset(ServerPlayer p) {
		Data d = data(p);
		if (d.infinity) infinity(p, false);
		d.charging = false;
		d.holding = null;
		Charged.drop(p, d);
		d.cleave = 0;
		Fists.off(p, d);
		Fists.cancel(p);
		d.bracing = false;
		for (int fx : new int[] {d.dodgeFx, d.mirrorFx, d.defenseFx, d.crestFx}) stopFx(p.level(), fx);
		d.dodge = d.mirror = d.defense = d.anger = d.crest = 0;
		Barrier.shell(p, false);
		d.past.clear();
		d.orb = null;
		d.owed.clear();
		d.requiem = null;
		d.grab = null;
		guard(p, d, false);
	}

	// ---- toggles ----

	static void infinity(ServerPlayer p, boolean on) {
		Data d = data(p);
		d.infinity = on;
		if (on) {
			d.infinityFx = newFx();
			sound(p.level(), p.position(), SoundEvents.BEACON_ACTIVATE, 1, 1.8F);
		} else {
			for (Entity e : d.frozen) e.setNoGravity(false);
			d.frozen.clear();
			stopFx(p.level(), d.infinityFx);
			sound(p.level(), p.position(), SoundEvents.BEACON_DEACTIVATE, 1, 1.8F);
		}
	}

	private static void tickInfinity(ServerPlayer p, Data d) {
		ServerLevel level = p.level();
		if (p.tickCount % 10 == 0) fx(level, FxKind.INFINITY, d.infinityFx, p, p.position(), Vec3.ZERO, 1, 0xFF9FE8FF, p.tickCount % 1000, p.tickCount % 1000 + 14);
		Vec3 c = p.getBoundingBox().getCenter();
		d.frozen.removeIf(e -> {
			if (!e.isRemoved() && e.distanceToSqr(c) < 25) return false;
			e.setNoGravity(false);
			return true;
		});
		for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(3.5))) {
			if (e instanceof Projectile pr) {
				if (pr.getOwner() == p) continue;
				if (!d.frozen.contains(e) && !e.isNoGravity()) { e.setNoGravity(true); d.frozen.add(e); }
				move(e, Vec3.ZERO);
			} else if (e instanceof LivingEntity t && canHit(p, t)) {
				double dist = Math.max(0.1, t.getBoundingBox().getCenter().distanceTo(c));
				if (dist < 2.6) {
					Vec3 out = new Vec3(t.getX() - p.getX(), 0, t.getZ() - p.getZ());
					move(t, (out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize()).scale(0.12 * (2.6 - dist) + 0.02).add(0, Math.min(0, t.getDeltaMovement().y), 0));
				}
			}
		}
	}

	/** Several powers may lift the same player: flight goes with the last one. */
	static void flight(ServerPlayer p, int why, boolean on) {
		Data d = data(p);
		d.fly = on ? d.fly | why : d.fly & ~why;
		var a = p.getAbilities();
		if (d.fly != 0) {
			if (!a.mayfly) { a.mayfly = true; d.gaveFlight = true; }
			if (d.gaveFlight) a.setFlyingSpeed(0.12F);
		} else {
			d.noFall = 200;
			if (d.gaveFlight) {
				a.setFlyingSpeed(0.05F);
				if (!p.isCreative() && !p.isSpectator()) { a.mayfly = false; a.flying = false; }
				d.gaveFlight = false;
			}
		}
		p.onUpdateAbilities();
	}

	/** A change of game mode forgets the flight that was given. */
	static void flightAgain(ServerPlayer p) {
		if (data(p).fly != 0) flight(p, 0, true);
	}

	public static boolean matrix(ServerPlayer p) {
		return data(p).matrix;
	}

	/** What the arts give all the time. */
	private static void passive(ServerPlayer p, Data d) {
		float swift = !Progress.has(p, Art.LUMIERE) ? 0 : Progress.perk(p, Art.LUMIERE, 35) ? 0.6F : 0.4F;
		if (Progress.has(p, Art.VENT) && Progress.perk(p, Art.VENT, 35)) swift += 0.2F;
		if (swift != d.swift) {
			d.swift = swift;
			modifier(p, "passive", Attributes.MOVEMENT_SPEED, swift, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, swift > 0);
		}
		float rock = !Progress.has(p, Art.TERRE) ? 0 : Progress.perk(p, Art.TERRE, 35) ? 8 : 4;
		if (rock != d.rock) {
			d.rock = rock;
			modifier(p, "rock", Attributes.ARMOR, rock, AttributeModifier.Operation.ADD_VALUE, rock > 0);
			modifier(p, "rock", Attributes.KNOCKBACK_RESISTANCE, rock / 10, AttributeModifier.Operation.ADD_VALUE, rock > 0);
		}
		if (Progress.has(p, Art.EAU)) {
			if (p.isUnderWater()) p.setAirSupply(p.getMaxAirSupply());
			if (p.tickCount % (Progress.perk(p, Art.EAU, 35) ? 20 : 40) == 0 && p.isInWaterOrRain()) p.heal(1);
		}
		if (Progress.has(p, Art.END) && Progress.perk(p, Art.END, 35)) walkVoid(p, d);
	}

	/** Whoever falls out of the world stands again where they last stood. */
	private static void walkVoid(ServerPlayer p, Data d) {
		ServerLevel level = p.level();
		if (p.onGround() && p.getY() > level.getMinY()) {
			d.ground = p.position();
			d.groundLevel = level;
		} else if (p.getY() < level.getMinY() - 12 && d.ground != null && d.groundLevel == level) {
			Vec3 at = d.ground;
			fx(level, FxKind.BLINK, newFx(), null, p.position(), Vec3.ZERO, 1, Art.END.color, 0, 10);
			p.teleportTo(level, at.x, at.y + 0.1, at.z, Set.of(), p.getYRot(), p.getXRot(), true);
			move(p, Vec3.ZERO);
			p.resetFallDistance();
			// the ground itself may be gone
			Domains.effect(p, MobEffects.SLOW_FALLING, 100, 0);
			fx(level, FxKind.BLINK, newFx(), null, at, Vec3.ZERO, 1, Art.END.color, 0, 10);
			sound(level, at, SoundEvents.ENDERMAN_TELEPORT, 1, 0.6F);
		}
	}

	static void modifier(ServerPlayer p, String name, net.minecraft.core.Holder<Attribute> attribute, double amount, AttributeModifier.Operation op, boolean on) {
		var inst = p.getAttribute(attribute);
		if (inst == null) return;
		var id = ZenkaiMod.id(name);
		if (on) inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
		else inst.removeModifier(id);
	}

	// ---- guard: arms crossed, while sneaking ----

	private static void tickGuard(ServerPlayer p, Data d) {
		guard(p, d, d.bracing && usable(p) && p.isShiftKeyDown() && Magic.level(p) >= Magic.GUARD && p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty()
			&& Fists.strike(p) == null && (free(p) || d.energy >= 1));
		if (d.guard && p.tickCount % 10 == 0) guardFx(p, d, 1);
	}

	private static void guard(ServerPlayer p, Data d, boolean on) {
		if (d.guard == on) return;
		d.guard = on;
		double k = (Magic.level(p) - 1) / (Magic.MAX - 1.0);
		modifier(p, "protection", Attributes.ARMOR, 2 + 8 * k, AttributeModifier.Operation.ADD_VALUE, on);
		modifier(p, "protection", Attributes.KNOCKBACK_RESISTANCE, 0.2 + 0.8 * k, AttributeModifier.Operation.ADD_VALUE, on);
		if (on) {
			d.guardFx = newFx();
			guardFx(p, d, 1);
		} else stopFx(p.level(), d.guardFx);
	}

	private static void guardFx(ServerPlayer p, Data d, float size) {
		Art a = Progress.style(p);
		fx(p.level(), FxKind.GUARD, d.guardFx, p, p.position(), Vec3.ZERO, size, a == null ? 0xFF8FB8FF : a.color, p.tickCount % 1000, p.tickCount % 1000 + 14);
	}

	/** What is left of a blow. Each health point saved burns energy; hunger and the void are not blows. */
	public static float guard(ServerPlayer p, DamageSource src, float amount) {
		if (src.getEntity() != null) {
			if (src.getEntity() instanceof Boss b && b.ghost != null) amount = b.ghost.limit(p, src.is(SPELL_DAMAGE) || src.is(VOID_DAMAGE) ? amount : b.ghost.fists(amount));
			else if (Servants.owner(src.getEntity()) instanceof Ghost g) amount = g.fists(amount);
		}
		// armour helps the body a little less than bare skin; what goes through armour is there for those who wear one
		if (src.getEntity() != null && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) amount *= 1 - Magic.body(Magic.level(p)) * (1 - (src.is(VOID_DAMAGE) ? 0.8F : 0.15F) * Math.min(1, p.getArmorValue() / 20F));
		Data d = data(p);
		if (!d.guard || amount <= 0 || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypeTags.BYPASSES_EFFECTS)) return amount;
		float saved = amount * Progress.guard(Magic.level(p), d.energy);
		if (!free(p)) {
			saved = Math.min(saved, d.energy / GUARD_COST);
			d.energy -= saved * GUARD_COST;
		}
		guardFx(p, d, 2);
		// who strikes a guard does not calm down behind it
		if (src.getEntity() instanceof net.minecraft.world.entity.NeutralMob n) n.startPersistentAngerTimer();
		sound(p.level(), p.position(), SoundEvents.SHIELD_BLOCK.value(), 0.6F, 1.5F);
		return amount - saved;
	}

	// ---- damage ----

	private static boolean allowDamage(LivingEntity victim, DamageSource src, float amount) {
		Servants.Servant servant = Servants.of(victim);
		if (servant != null) return Servants.allowDamage(servant, src);
		if (!(victim instanceof ServerPlayer p) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
		Data d = data(p);
		Entity from = src.getEntity();
		if (from != null && Servants.owner(from) == p) return false;
		if (from instanceof LivingEntity && from != p) {
			if (d.foes.size() > 200) d.foes.clear();
			d.foes.add(from.getUUID());
		}
		if (d.matrix) return false;
		if (d.untouchable) {
			// in the palace a blow comes out in the back of whoever gave it
			if (from instanceof LivingEntity t && t != p && canHit(p, t) && Domains.inOwn(p, Spell.DOMAIN_PALACE, t)) with(Spell.DOMAIN_PALACE, () -> later(p, 1, () -> {
				if (!t.isAlive()) return;
				Vec3 back = t.position().subtract(Vec3.directionFromRotation(0, t.getYRot()).scale(0.9)).add(0, 1.1, 0);
				fx(p.level(), FxKind.PORTAL, newFx(), null, back, Vec3.ZERO, t.position().add(0, 1.1, 0).subtract(back).normalize(), 0.6F, Spell.PORTALS.color, 0, 10);
				hitVoid(p, t, Math.min(60, 1.5F * amount));
			}));
			return false;
		}
		if (src.is(DamageTypeTags.IS_FALL) && (d.infinity || Progress.has(p, Art.VENT) || d.noFall > 0 || Progress.has(p, Art.END))) return false;
		boolean fire = src.is(DamageTypeTags.IS_FIRE) && Progress.has(p, Art.FEU);
		if (fire || src.is(DamageTypeTags.IS_LIGHTNING) && Progress.has(p, Art.FOUDRE)) {
			p.clearFire();
			if (fire && Progress.perk(p, Art.FEU, 35) && Math.abs(p.tickCount - d.warmed) >= 10) {
				d.warmed = p.tickCount;
				p.heal(1);
			}
			return false;
		}
		// nothing that comes from somebody else gets through Infinity
		if (d.infinity && (from != null || src.getDirectEntity() != null)) {
			if (!(from instanceof Boss)) return false;
			// except the sure hit of a domain; and stopping a keeper is tiring
			if (!inDomain()) {
				if (!pay(p, STOP_COST)) infinity(p, false);
				return false;
			}
		}
		return !(d.dodge > 0 && from != null && from != p && pay(p, 12) && End.dodge(p));
	}

	/** Keepers and mobs put void in their blows only to get through armour. */
	public static boolean totemHelps(DamageSource src) {
		return src.is(VOID_DAMAGE) && !(src.getEntity() instanceof Player);
	}

	/** A totem just worked. In a duel the chain under way would kill again at once: two seconds to get out of it. */
	public static void saved(ServerPlayer p) {
		if (!Duel.on(p)) return;
		p.invulnerableTime = 40;
		Domains.effect(p, net.minecraft.world.effect.MobEffects.RESISTANCE, 40, 4);
	}

	/** After a blow that did not kill: taken is what was really lost, base what it was before armour. */
	private static void hurt(LivingEntity victim, DamageSource src, float base, float taken, boolean blocked) {
		Entity from = src.getEntity();
		if (victim instanceof ServerPlayer p && from instanceof LivingEntity t && canHit(p, t)) {
			Judgement.struck(p, data(p), t, base);
			if (data(p).crest > 0) Blood.struck(p, t);
		}
		if (!src.is(SPELL_DAMAGE) && !src.is(VOID_DAMAGE)) teach(victim, from, taken);
	}

	/** Mastery from what is not a technique: the blows of the servants, and one's own for the arts that hardly hurt. */
	private static void teach(LivingEntity victim, Entity from, float amount) {
		if (Servants.of(victim) != null || victim.entityTags().contains(CLONE_TAG)) return;
		ServerPlayer owner = Servants.owner(from);
		if (owner != null) Progress.hurt(owner, Art.OMBRES, victim, amount);
		else if (from instanceof ServerPlayer p && Progress.artOf(p) != null && Progress.artOf(p).melee) Progress.hurt(p, Progress.artOf(p), victim, amount);
	}

	private static void killed(LivingEntity victim, DamageSource src) {
		if (!src.is(SPELL_DAMAGE) && !src.is(VOID_DAMAGE)) teach(victim, src.getEntity(), victim.getMaxHealth() * 0.25F);
		ServerPlayer p = src.getEntity() instanceof ServerPlayer q ? q : Servants.owner(src.getEntity());
		if (p == null) return;
		// with an empty hand, by the hand: neither weapon, nor technique, nor servant
		if (src.getEntity() == p && src.getDirectEntity() == p && src.is(DamageTypes.PLAYER_ATTACK) && p.getMainHandItem().isEmpty()) Magic.killed(p, victim);
		if (victim instanceof Boss) return;
		Servants.killed(p, victim);
	}

	static boolean canHit(ServerPlayer c, LivingEntity t) {
		if (c instanceof Ghost g) return g.strikes(t);
		if (t instanceof Boss b) return b.fights(c);
		if (t == c || !t.isAlive() || t.isSpectator() || t instanceof ArmorStand || t.entityTags().contains(CLONE_TAG) || Servants.owner(t) == c || Barrier.shelters(c, t)) return false;
		if (t instanceof OwnableEntity o && o.getOwner() == c) return false;
		if (t instanceof Player other) return !other.isCreative() && c.canHarmPlayer(other);
		return !t.isAlliedTo(c);
	}

	/** Worth fighting: a monster, a player, or whoever started or was attacked. Leaves the animals alone. */
	static boolean foe(ServerPlayer c, LivingEntity t) {
		return canHit(c, t) && (hostile(t) || Servants.of(t) != null || c.getLastHurtMob() == t || c.getLastHurtByMob() == t
			|| t instanceof Mob m && m.getTarget() == c);
	}

	static boolean hostile(LivingEntity t) {
		return t instanceof Enemy || t instanceof Player || t instanceof Boss;
	}

	/** Too strong to be killed outright by a sentence. */
	static boolean boss(LivingEntity t) {
		return t.getMaxHealth() > 100;
	}

	/** Death, or half a life for a boss. */
	static boolean execute(ServerPlayer c, LivingEntity t, boolean teaches) {
		if (t instanceof Boss) return hit(c, t, t.getMaxHealth() * 0.25F, SPELL_DAMAGE, teaches, true);
		return hit(c, t, boss(t) ? t.getMaxHealth() * 0.5F : 100 + t.getMaxHealth() * 20, SPELL_DAMAGE, teaches, true);
	}

	static boolean hit(ServerPlayer c, LivingEntity t, float damage) {
		return hit(c, t, damage, SPELL_DAMAGE, true, false);
	}

	static boolean hitVoid(ServerPlayer c, LivingEntity t, float damage) {
		return hit(c, t, damage, VOID_DAMAGE, true, false);
	}

	/** Exactly this much, whatever the strength of the caster. */
	static boolean hitExact(ServerPlayer c, LivingEntity t, float damage) {
		return hit(c, t, damage, SPELL_DAMAGE, true, true);
	}

	private static boolean hit(ServerPlayer c, LivingEntity t, float damage, ResourceKey<DamageType> type, boolean teaches, boolean exact) {
		if (halted) return false;
		if (c instanceof Ghost g) return g.strike(t, damage, type, type == VOID_DAMAGE);
		if (!canHit(c, t) || inDomain() && Barrier.closed(t)) return false;
		t.invulnerableTime = 0;
		Art by = acting == null ? Progress.style(c) : acting.art;
		float before = t.getHealth(), force = Config.damage * Progress.might(c, acting);
		if (Progress.has(c, Art.ENERGIE)) force *= 1 + (Progress.perk(c, Art.ENERGIE, 35) ? 1 : 0.5F) * (1 - Math.min(1, c.getHealth() / c.getMaxHealth()));
		if (Progress.has(c, Art.OMBRES) && dark(c)) force *= Progress.perk(c, Art.OMBRES, 35) ? 1.5F : 1.3F;
		force *= 1 + 0.15F * data(c).anger;
		// the shrine doubles what its master casts inside
		if (Domains.inOwn(c, Spell.DOMAIN_SHRINE, c)) force *= 2;
		boolean done = t.hurtServer(c.level(), c.damageSources().source(type, c, c), exact ? damage : damage * force);
		t.invulnerableTime = 0;
		if (done && by == Art.SANG && acting != null && !exact && type == SPELL_DAMAGE && !bleeding) { bleeding = true; try { Blood.bleed(c, t, 80); } finally { bleeding = false; } }
		if (teaches && Servants.of(t) == null) Progress.hurt(c, by, t, before - Math.max(0, t.getHealth()));
		if (done && !t.isAlive()) {
			if (Progress.has(c, Art.TRANCHANT)) {
				boolean more = Progress.perk(c, Art.TRANCHANT, 35);
				c.heal(more ? 8 : 4);
				if (more) giveEnergy(c, 40);
			}
			recycle(c);
		}
		return done;
	}

	/** Passive of the digital: what is deleted gives its energy back. */
	static void recycle(ServerPlayer c) {
		if (!Progress.has(c, Art.DIGITAL)) return;
		boolean more = Progress.perk(c, Art.DIGITAL, 35);
		giveEnergy(c, more ? 120 : 60);
		if (more) c.heal(2);
	}

	private static boolean dark(ServerPlayer p) {
		return p.level().isDarkOutside() || p.level().getMaxLocalRawBrightness(p.blockPosition()) < 7;
	}

	static void move(Entity e, Vec3 speed) {
		// a duel is not won by throwing the other one into the sky
		if (e instanceof ServerPlayer p && Duel.on(p)) speed = new Vec3(Math.clamp(speed.x, -1.8, 1.8), Math.min(speed.y, 1.1), Math.clamp(speed.z, -1.8, 1.8));
		e.setDeltaMovement(speed);
		e.hurtMarked = true;
	}

	static List<LivingEntity> around(ServerPlayer c, Vec3 center, double r) {
		return c.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, r * 2, r * 2, r * 2),
			t -> canHit(c, t) && t.getBoundingBox().getCenter().distanceTo(center) < r + t.getBbWidth() / 2);
	}

	/** Living targets touched by a thick segment. */
	static List<LivingEntity> along(ServerPlayer c, Vec3 a, Vec3 b, double r) {
		return c.level().getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(r), t -> {
			if (!canHit(c, t)) return false;
			AABB box = t.getBoundingBox().inflate(r);
			return box.contains(a) || box.contains(b) || box.clip(a, b).isPresent();
		});
	}

	/** Damage falling off with distance, outward push, crater, sound and picture. */
	static void blast(ServerPlayer c, Vec3 at, double r, float damage, double push, double crater, int color) {
		for (LivingEntity t : around(c, at, r)) {
			Vec3 d = t.getBoundingBox().getCenter().subtract(at);
			double f = 1 - 0.6 * Math.min(1, d.length() / r);
			hit(c, t, (float) (damage * f));
			Vec3 dir = d.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : d.normalize();
			move(t, dir.scale(push * f).add(0, 0.25 * push * f, 0));
		}
		carve(c, at, crater, false);
		fx(c.level(), FxKind.BLAST, newFx(), null, at, Vec3.ZERO, (float) r, color, 0, 16);
		c.level().playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, (float) Math.min(6, 1 + r / 2), 0.7F + c.getRandom().nextFloat() * 0.3F);
	}

	/** Removes blocks without drops. Chests and other block entities, liquids and bedrock are always spared. */
	static void carve(ServerPlayer c, Vec3 at, double r, boolean strong) {
		carve(c, at, r, strong, s -> true, -1e9);
	}

	static void carve(ServerPlayer c, Vec3 at, double r, boolean strong, Predicate<BlockState> filter, double minY) {
		ServerLevel level = c.level();
		if (!Config.breakBlocks || r <= 0 || !c.mayBuild() || !level.mayInteract(c, BlockPos.containing(at))) return;
		int n = (int) Math.ceil(r);
		BlockPos o = BlockPos.containing(at);
		for (BlockPos pos : BlockPos.betweenClosed(o.offset(-n, -n, -n), o.offset(n, n, n))) {
			if (pos.getY() < minY || !level.isLoaded(pos)) continue;
			double dist = Vec3.atCenterOf(pos).distanceTo(at);
			if (dist > r - (strong ? 0 : c.getRandom().nextDouble() * 0.9)) continue;
			BlockState s = level.getBlockState(pos);
			if (s.isAir() || s.hasBlockEntity() || !s.getFluidState().isEmpty() || s.getDestroySpeed(level, pos) < 0) continue;
			if (!strong && s.getBlock().getExplosionResistance() > 100 || !filter.test(s)) continue;
			Inverse.torn(level, pos, s);
			level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), 3);
		}
	}

	// ---- aiming ----

	static BlockHitResult clip(ServerPlayer p, Vec3 from, Vec3 to) {
		return p.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
	}

	/** Where the player looks: first block, or the end of the range. */
	static Vec3 aim(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition();
		return clip(p, eye, eye.add(look(p).scale(range))).getLocation();
	}

	static LivingEntity aimEntity(ServerPlayer p, double range, double tolerance) {
		Vec3 eye = p.getEyePosition(), end = aim(p, range);
		LivingEntity best = null;
		double bestDist = Double.MAX_VALUE;
		for (LivingEntity t : along(p, eye, end, tolerance)) {
			double d = t.distanceToSqr(eye);
			if (d < bestDist) { best = t; bestDist = d; }
		}
		return best;
	}

	// ---- tasks, effects, sounds ----

	static void run(ServerPlayer c, int duration, IntPredicate body, Runnable end) {
		Task k = new Task();
		k.level = c.level();
		k.caster = c;
		k.by = acting;
		k.duration = duration;
		k.body = body;
		k.end = end;
		tasks.add(k);
	}

	static void later(ServerPlayer c, int delay, Runnable r) {
		run(c, delay + 1, t -> { if (t == delay) r.run(); return true; }, null);
	}

	/** Cuts short everything somebody started, and lets go of their keys. */
	static void halt(ServerPlayer c) {
		for (Task k : tasks) if (k.caster == c) {
			k.body = t -> false;
			k.end = harmless(k.end);
		}
		Data d = data(c);
		d.charging = false;
		stopFx(c.level(), d.chargeFx);
		if (d.holding != null) stopFx(c.level(), d.holdFx);
		d.holding = null;
		Charged.drop(c, d);
	}

	/** What a technique leaves tidy when it ends, without its last blow (see hit). */
	private static Runnable harmless(Runnable end) {
		return end == null ? null : () -> {
			halted = true;
			try { end.run(); }
			finally { halted = false; }
		};
	}

	public interface Impact { void at(Vec3 pos, LivingEntity target); }

	/** A flying ball: stops on the first enemy or block, or flies through everything when piercing. */
	static void shoot(ServerPlayer c, FxKind kind, Vec3 from, Vec3 thrown, float size, int color, int life, boolean pierce, Impact each, Impact impact) {
		int id = newFx();
		ServerLevel level = c.level();
		fx(level, kind, id, null, from, thrown, size, color, 0, life);
		Vec3[] pos = {from}, speed = {thrown};
		boolean[] done = {false};
		run(c, life, t -> {
			Vec3 a = pos[0], b = a.add(speed[0]);
			Vec3[] out = Doors.through(level, a, b);
			if (out != null) {
				a = pos[0] = out[0];
				speed[0] = out[1];
				b = a.add(speed[0]);
				fx(level, kind, id, null, a.subtract(speed[0].scale(t)), speed[0], size, color, t, life);
			}
			if (!level.isLoaded(BlockPos.containing(b))) return false;
			if (!pierce) {
				LivingEntity first = null;
				double best = Double.MAX_VALUE;
				for (LivingEntity e : along(c, a, b, size)) {
					double d = e.distanceToSqr(a);
					if (d < best) { best = d; first = e; }
				}
				BlockHitResult h = clip(c, a, b);
				boolean block = h.getType() != HitResult.Type.MISS;
				if (first != null && (!block || best <= h.getLocation().distanceToSqr(a) + 1)) {
					done[0] = true;
					impact.at(first.getBoundingBox().getCenter(), first);
					return false;
				}
				if (block) {
					done[0] = true;
					impact.at(h.getLocation(), null);
					return false;
				}
			}
			pos[0] = b;
			if (each != null) each.at(b, null);
			return true;
		}, () -> {
			stopFx(level, id);
			if (!done[0] && impact != null && c.isAlive()) impact.at(pos[0], null);
		});
	}

	static int newFx() {
		return nextFx++;
	}

	static void fx(ServerLevel level, FxKind kind, int id, Entity owner, Vec3 pos, Vec3 dir, float size, int color, int age, int duration) {
		fx(level, kind, id, owner, pos, dir, Vec3.ZERO, size, color, age, duration);
	}

	static void fx(ServerLevel level, FxKind kind, int id, Entity owner, Vec3 pos, Vec3 dir, Vec3 side, float size, int color, int age, int duration) {
		if (owner instanceof Ghost g) owner = g.boss;
		CustomPacketPayload packet = new Net.Fx(kind.ordinal(), id, owner == null ? 0 : owner.getId(), pos, dir, side, size, color, age, duration);
		for (ServerPlayer p : PlayerLookup.around(level, pos, 160)) send(p, packet);
	}

	static void near(ServerLevel level, Vec3 pos, CustomPacketPayload packet) {
		for (ServerPlayer p : PlayerLookup.around(level, pos, 96)) send(p, packet);
	}

	static void stopFx(ServerLevel level, int id) {
		if (id == 0) return;
		for (ServerPlayer p : PlayerLookup.level(level)) send(p, new Net.FxStop(id));
	}

	private static void send(ServerPlayer p, CustomPacketPayload packet) {
		if (ServerPlayNetworking.canSend(p, packet.type())) ServerPlayNetworking.send(p, packet);
	}

	static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, volume, pitch);
	}
}
