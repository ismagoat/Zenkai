package io.github.ismagoat.zenkai;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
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
	public static final int FLAG_INFINITY = 1, FLAG_SAIYAN = 2, FLAG_BLACK_FLASH = 4, FLAG_CHARGING = 8;
	static final String CLONE_TAG = "zenkai_clone";
	private static final ResourceKey<DamageType> SPELL_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, ZenkaiMod.id("spell"));

	/** Per player, not saved: everybody starts a session with full energy and no toggle. */
	public static final class Data {
		public float energy = Config.maxEnergy;
		public final int[] cooldowns = new int[Spell.ALL.length];
		boolean charging, saiyan, infinity, gaveFlight;
		int blackFlash, holdTicks, charge, noFall;
		Spell holding;
		int holdFx, chargeFx, infinityFx, saiyanFx, flashFx;
		final List<Entity> frozen = new ArrayList<>();
	}

	/** A spell that lasts. body returns false to stop early; end always runs once. */
	private static final class Task {
		ServerLevel level;
		ServerPlayer caster;
		int t, duration;
		IntPredicate body;
		Runnable end;
	}

	private static final Map<UUID, Data> DATA = new HashMap<>();
	private static List<Task> tasks = new ArrayList<>();
	private static int nextFx = 1;

	private Engine() {}

	public static Data data(Player p) {
		return DATA.computeIfAbsent(p.getUUID(), u -> new Data());
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Engine::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
			for (Task task : tasks) end(task);
			tasks.clear();
			for (ServerPlayer p : s.getPlayerList().getPlayers()) reset(p);
			DATA.clear();
		});
		ServerPlayerEvents.LEAVE.register(p -> { reset(p); DATA.remove(p.getUUID()); });
		ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> {
			if (!alive) DATA.remove(p.getUUID());
			else if (data(p).saiyan) saiyan(p, true);
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, src) -> { if (e instanceof ServerPlayer p) reset(p); });
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(Engine::allowDamage);
		// clones saved with the world by a crash or an autosave must not come back
		ServerEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e.entityTags().contains(CLONE_TAG) && !Spells.LIVE_CLONES.contains(e.getUUID())) e.discard();
		});
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			if (player instanceof ServerPlayer p && !p.isSpectator() && target instanceof LivingEntity t && canHit(p, t)) {
				Data d = data(p);
				boolean lucky = p.getAttackStrengthScale(0.5F) > 0.9F && p.getRandom().nextInt(12) == 0;
				if (d.blackFlash > 0 || lucky) {
					d.blackFlash = 0;
					stopFx(p.level(), d.flashFx);
					Spells.blackFlash(p, t);
				}
			}
			return InteractionResult.PASS;
		});
	}

	// ---- input ----

	static void input(ServerPlayer p, int spell, boolean press) {
		Data d = data(p);
		if (spell < 0) {
			d.charging = press && usable(p);
			if (!d.charging) stopFx(p.level(), d.chargeFx);
			return;
		}
		if (spell >= Spell.ALL.length) return;
		Spell s = Spell.ALL[spell];
		if (!press) {
			if (d.holding == s) release(p, d);
			return;
		}
		if (!usable(p) || d.holding != null) return;
		// turning a toggle off is free
		if (s == Spell.INFINITY && d.infinity) { infinity(p, false); return; }
		if (s == Spell.SUPER_SAIYAN && d.saiyan) { saiyan(p, false); return; }
		if (d.cooldowns[spell] > 0) return;
		if (!pay(p, s.startCost())) {
			p.sendOverlayMessage(Component.translatable("zenkai.no_energy"));
			return;
		}
		if (s.charge > 0) {
			d.holding = s;
			d.holdTicks = 0;
			d.charge = 0;
			d.holdFx = newFx();
		} else {
			cooldown(p, s, 1);
			Spells.cast(p, s, d);
		}
	}

	static void release(ServerPlayer p, Data d) {
		Spell s = d.holding;
		d.holding = null;
		stopFx(p.level(), d.holdFx);
		if (!p.isAlive()) return;
		float c = s.power(d.charge);
		cooldown(p, s, 0.25F + 0.75F * c);
		Charged.release(p, s, c, s.ruin(d.charge));
	}

	private static void cooldown(ServerPlayer p, Spell s, float part) {
		int ticks = Math.round(s.cooldown * part);
		data(p).cooldowns[s.ordinal()] = free(p) ? Math.min(ticks, 10) : ticks;
	}

	private static boolean usable(ServerPlayer p) {
		return p.isAlive() && !p.isSpectator() && !p.isSleeping();
	}

	static boolean free(ServerPlayer p) {
		return Config.infiniteEnergy || p.isCreative();
	}

	static boolean pay(ServerPlayer p, float cost) {
		if (free(p)) return true;
		Data d = data(p);
		if (d.energy < cost) return false;
		d.energy -= cost;
		return true;
	}

	// ---- tick ----

	private static void tick(MinecraftServer server) {
		for (ServerPlayer p : new ArrayList<>(server.getPlayerList().getPlayers())) tickPlayer(p);
		List<Task> running = tasks;
		tasks = new ArrayList<>();
		for (Task k : running) {
			boolean go = k.caster.isAlive() && !k.caster.isRemoved() && k.caster.level() == k.level && k.t < k.duration;
			if (go) go = k.body.test(k.t++);
			if (go) tasks.add(k);
			else end(k);
		}
	}

	private static void end(Task k) {
		if (k.end != null) k.end.run();
	}

	private static void tickPlayer(ServerPlayer p) {
		Data d = data(p);
		for (int i = 0; i < d.cooldowns.length; i++) if (d.cooldowns[i] > 0) d.cooldowns[i]--;
		if (d.noFall > 0) d.noFall--;
		if (p.isAlive()) {
			float regen = (d.saiyan ? 3 : 2) * Config.regen;
			if (d.charging) {
				if (!usable(p)) d.charging = false;
				regen += 14 * Config.regen;
				if (p.tickCount % 10 == 0 || d.chargeFx == 0) {
					if (d.chargeFx == 0) d.chargeFx = newFx();
					fx(p.level(), FxKind.CHARGE, d.chargeFx, p, p.position(), Vec3.ZERO, 1, d.saiyan ? 0xFFFFC91F : 0xFF6FB6FF, p.tickCount % 1000, p.tickCount % 1000 + 14);
				}
				if (p.tickCount % 12 == 0) sound(p.level(), p.position(), SoundEvents.BEACON_AMBIENT, 1, 1.7F);
			} else if (d.chargeFx != 0) {
				stopFx(p.level(), d.chargeFx);
				d.chargeFx = 0;
			}
			d.energy = Math.min(Config.maxEnergy, d.energy + regen);
			if (free(p)) d.energy = Config.maxEnergy;

			if (d.infinity) {
				if (!pay(p, 3.5F)) infinity(p, false);
				else tickInfinity(p, d);
			}
			if (d.saiyan) {
				if (!pay(p, 2)) saiyan(p, false);
				else if (p.tickCount % 10 == 0) fx(p.level(), FxKind.SSJ, d.saiyanFx, p, p.position(), Vec3.ZERO, 1, 0xFFFFC91F, p.tickCount % 1000, p.tickCount % 1000 + 14);
			}
			if (d.blackFlash > 0 && --d.blackFlash % 10 == 0)
				fx(p.level(), FxKind.BLACK_FLASH_READY, d.flashFx, p, p.position(), Vec3.ZERO, 1, 0xFFE0102A, 0, 14);
			if (d.holding != null) {
				if (!usable(p)) release(p, d);
				else {
					Spell s = d.holding;
					// short of energy, the charge simply stops growing
					if (d.charge < s.fullCharge() && pay(p, s.chargeCost(d.charge))) {
						d.charge++;
						if (d.charge == s.charge) sound(p.level(), p.position(), SoundEvents.BEACON_POWER_SELECT, 1.5F, 1.8F);
						if (d.charge == s.charge + Spell.PAUSE) sound(p.level(), p.position(), SoundEvents.WARDEN_SONIC_CHARGE, 2, 0.5F);
						if (d.charge == s.fullCharge()) sound(p.level(), p.position(), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 2, 0.5F);
					}
					Charged.hold(p, s, d.holdFx, s.power(d.charge) + s.ruin(d.charge), d.holdTicks++);
				}
			}
		}
		if (p.tickCount % 2 == 0) {
			int flags = (d.infinity ? FLAG_INFINITY : 0) | (d.saiyan ? FLAG_SAIYAN : 0) | (d.blackFlash > 0 ? FLAG_BLACK_FLASH : 0) | (d.charging ? FLAG_CHARGING : 0);
			send(p, new Net.State(d.energy, Config.maxEnergy, d.holding == null ? -1 : d.holding.power(d.charge) + d.holding.ruin(d.charge), flags, d.cooldowns.clone()));
		}
	}

	private static void reset(ServerPlayer p) {
		Data d = data(p);
		if (d.infinity) infinity(p, false);
		if (d.saiyan) saiyan(p, false);
		d.charging = false;
		d.holding = null;
		d.blackFlash = 0;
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

	static void saiyan(ServerPlayer p, boolean on) {
		Data d = data(p);
		d.saiyan = on;
		modifier(p, Attributes.MOVEMENT_SPEED, 0.7, AttributeModifier.Operation.ADD_MULTIPLIED_BASE, on);
		modifier(p, Attributes.ATTACK_DAMAGE, 12, AttributeModifier.Operation.ADD_VALUE, on);
		modifier(p, Attributes.ATTACK_SPEED, 4, AttributeModifier.Operation.ADD_VALUE, on);
		modifier(p, Attributes.ARMOR, 14, AttributeModifier.Operation.ADD_VALUE, on);
		modifier(p, Attributes.KNOCKBACK_RESISTANCE, 0.8, AttributeModifier.Operation.ADD_VALUE, on);
		modifier(p, Attributes.JUMP_STRENGTH, 0.35, AttributeModifier.Operation.ADD_VALUE, on);
		modifier(p, Attributes.MAX_HEALTH, 20, AttributeModifier.Operation.ADD_VALUE, on);
		var a = p.getAbilities();
		if (on) {
			if (d.saiyanFx == 0) d.saiyanFx = newFx();
			if (!a.mayfly) { a.mayfly = true; d.gaveFlight = true; }
			if (d.gaveFlight) a.setFlyingSpeed(0.12F);
		} else {
			stopFx(p.level(), d.saiyanFx);
			d.saiyanFx = 0;
			d.noFall = 200;
			if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
			if (d.gaveFlight) {
				a.setFlyingSpeed(0.05F);
				if (!p.isCreative() && !p.isSpectator()) { a.mayfly = false; a.flying = false; }
				d.gaveFlight = false;
			}
			sound(p.level(), p.position(), SoundEvents.BEACON_DEACTIVATE, 1, 1.2F);
		}
		p.onUpdateAbilities();
	}

	private static void modifier(ServerPlayer p, net.minecraft.core.Holder<Attribute> attribute, double amount, AttributeModifier.Operation op, boolean on) {
		var inst = p.getAttribute(attribute);
		if (inst == null) return;
		var id = ZenkaiMod.id("super_saiyan");
		if (on) inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
		else inst.removeModifier(id);
	}

	// ---- damage ----

	private static boolean allowDamage(LivingEntity victim, DamageSource src, float amount) {
		if (!(victim instanceof ServerPlayer p) || src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
		Data d = data(p);
		if (src.is(DamageTypeTags.IS_FALL) && (d.saiyan || d.infinity || d.noFall > 0)) return false;
		// nothing that comes from somebody else gets through Infinity
		return !(d.infinity && (src.getEntity() != null || src.getDirectEntity() != null));
	}

	static boolean canHit(ServerPlayer c, LivingEntity t) {
		if (t == c || !t.isAlive() || t.isSpectator() || t instanceof ArmorStand || t.entityTags().contains(CLONE_TAG)) return false;
		if (t instanceof OwnableEntity o && o.getOwner() == c) return false;
		if (t instanceof Player other) return !other.isCreative() && c.canHarmPlayer(other);
		return !t.isAlliedTo(c);
	}

	static boolean hit(ServerPlayer c, LivingEntity t, float damage) {
		if (!canHit(c, t)) return false;
		t.invulnerableTime = 0;
		boolean done = t.hurtServer(c.level(), c.damageSources().source(SPELL_DAMAGE, c, c), damage * Config.damage * (data(c).saiyan ? 1.6F : 1));
		t.invulnerableTime = 0;
		return done;
	}

	static void move(Entity e, Vec3 speed) {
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
		return clip(p, eye, eye.add(p.getLookAngle().scale(range))).getLocation();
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
		k.duration = duration;
		k.body = body;
		k.end = end;
		tasks.add(k);
	}

	static void later(ServerPlayer c, int delay, Runnable r) {
		run(c, delay + 1, t -> { if (t == delay) r.run(); return true; }, null);
	}

	public interface Impact { void at(Vec3 pos, LivingEntity target); }

	/** A flying ball: stops on the first enemy or block, or flies through everything when piercing. */
	static void shoot(ServerPlayer c, FxKind kind, Vec3 from, Vec3 speed, float size, int color, int life, boolean pierce, Impact each, Impact impact) {
		int id = newFx();
		ServerLevel level = c.level();
		fx(level, kind, id, null, from, speed, size, color, 0, life);
		Vec3[] pos = {from};
		boolean[] done = {false};
		run(c, life, t -> {
			Vec3 a = pos[0], b = a.add(speed);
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
		CustomPacketPayload packet = new Net.Fx(kind.ordinal(), id, owner == null ? 0 : owner.getId(), pos, dir, size, color, age, duration);
		for (ServerPlayer p : PlayerLookup.around(level, pos, 160)) send(p, packet);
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
