package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Domain expansions, one per innate art. In all of them the enemies can no longer cast; those with a barrier
 * also keep them inside. A caster may open several at once: they ignore each other. All of them grow with the
 * mastery of their art, and awaken at its last level.
 */
final class Domains {
	/** Ticks a domain takes to spread before it acts. */
	private static final int SPREAD = 14;

	static final class Domain {
		final Spell spell;
		final ServerPlayer owner;
		final ServerLevel level;
		final Vec3 center;
		final float radius;
		final boolean barrier;
		private final Set<LivingEntity> held = new HashSet<>();
		/** Those who cheated their way out are not caught again. */
		final Set<UUID> escaped = new HashSet<>();
		boolean closed;

		private Domain(Spell spell, ServerPlayer owner, float radius, boolean barrier) {
			this.spell = spell;
			this.owner = owner;
			this.level = owner.level();
			this.center = owner.position();
			this.radius = radius;
			this.barrier = barrier;
		}

		boolean holds(Entity e) {
			return e.level() == level && e.position().distanceTo(center) < radius && !escaped.contains(e.getUUID());
		}
	}

	private interface Act { boolean at(int t, List<LivingEntity> targets); }

	private static final List<Domain> OPEN = new ArrayList<>();

	private Domains() {}

	/** Whether something stands in this domain of its master. */
	static boolean inOwn(ServerPlayer p, Spell s, Entity e) {
		for (Domain d : OPEN) if (d.owner == p && d.spell == s && d.holds(e)) return true;
		return false;
	}

	/** A domain of this kind is still open: what it gives must not be taken away by the end of another. */
	static boolean open(ServerPlayer p, Spell s) {
		for (Domain d : OPEN) if (d.owner == p && d.spell == s) return true;
		return false;
	}

	/** Every domain somebody stands in. */
	static List<Domain> all(ServerPlayer p) {
		return OPEN.stream().filter(d -> d.holds(p)).toList();
	}

	/** Radius of a domain that is barely called, and the widest there is. */
	private static final float TAP = 10, WIDEST = 100;
	/** How long the key of the domain being opened was held, 0 to 1. */
	private static float share = 1;

	/** Largest radius of each domain when it is learnt. */
	private static float base(Spell s) {
		return switch (s) {
			case DOMAIN_SHRINE -> 26.4F;
			case DOMAIN_SHADOWS -> 24;
			case DOMAIN_MATRIX -> 40;
			case DOMAIN_CATACLYSM, DOMAIN_BLOOD -> 19;
			case DOMAIN_COURT, DOMAIN_STAIRS -> 18;
			default -> 17;
		};
	}

	/** From there to a hundred blocks at the top of the mastery. The keepers stay within their arena. */
	private static float widest(ServerPlayer p, float base, int level) {
		float k = Math.clamp((level - Progress.DOMAIN_LEVEL) / (float) (Progress.MAX - Progress.DOMAIN_LEVEL), 0, 1);
		return p instanceof Ghost ? base * (1 + 0.5F * k) : base + (WIDEST - base) * k;
	}

	/** Radius for a time the key was held: it grows faster and faster. */
	static float reach(ServerPlayer p, Spell s, float c) {
		return TAP + (widest(p, base(s), Progress.level(p, s.art)) - TAP) * c * c;
	}

	/** Radius of the largest domain somebody could open; smaller, for those who have none yet. */
	static float room(ServerPlayer p) {
		int level = 0;
		for (Art a : Art.ALL) if (a.kind == Art.Kind.SPECIFIC || a == Art.AVATAR) level = Math.max(level, Progress.level(p, a));
		return level >= Progress.DOMAIN_LEVEL ? widest(p, 17, level) : 10 + 7 * level / (float) Progress.DOMAIN_LEVEL;
	}

	/** Size of a domain opened now. Two walls at exactly the same place would flicker: the newest goes inside. */
	private static float size(ServerPlayer p, Spell s) {
		float r = reach(p, s, share);
		boolean again = true;
		while (again) {
			again = false;
			for (Domain d : OPEN) if (d.level == p.level() && Math.abs(d.radius - r) < 0.35F && d.center.distanceTo(p.position()) < 2) { r -= 0.5F; again = true; }
		}
		return r;
	}

	private static boolean awake(ServerPlayer p, Spell s) {
		return Progress.perk(p, s.art, Progress.MAX);
	}

	/** In the domain of somebody else. */
	static boolean caught(ServerPlayer p) {
		for (Domain d : OPEN) if (d.owner != p && d.holds(p) && canHit(d.owner, p)) return true;
		return false;
	}

	/** Caught, and without a barrier: no technique but another domain. */
	static boolean silenced(ServerPlayer p) {
		if (Barrier.closed(p)) return false;
		for (Domain d : OPEN) if (d.owner != p && d.holds(p) && canHit(d.owner, p)) return true;
		return false;
	}

	private static Domain open(ServerPlayer p, Spell s, Vec3 dir, float r, int life, boolean barrier, Act act, Runnable end) {
		// those of a keeper are shorter: nobody else can end them
		int span = p instanceof Ghost ? life * 3 / 5 : life;
		ServerLevel level = p.level();
		Domain o = new Domain(s, p, r, barrier);
		OPEN.add(o);
		FxKind kind = FxKind.valueOf(s.id.toUpperCase(java.util.Locale.ROOT));
		int id = newFx();
		run(p, span, t -> {
			if (o.closed) return false;
			if (t % 20 == 0) fx(level, kind, id, p, o.center, dir, r, s.color, t, span);
			List<LivingEntity> targets = Engine.around(p, o.center, r);
			targets.removeIf(e -> o.escaped.contains(e.getUUID()));
			List<LivingEntity> all = barrier ? List.copyOf(targets) : targets;
			targets.removeIf(Barrier::closed);
			if (barrier && t >= SPREAD) {
				o.held.addAll(all);
				o.held.removeIf(e -> !e.isAlive() || e.level() != level || o.escaped.contains(e.getUUID()));
				for (LivingEntity e : o.held) {
					Vec3 out = e.position().subtract(o.center);
					double dist = out.length();
					if (dist > r + 2) {
						Vec3 back = o.center.add(out.scale((r - 2) / dist));
						e.teleportTo(back.x, Math.max(back.y, o.center.y), back.z);
					} else if (dist > r - 1) move(e, out.scale(-0.5 / dist));
				}
			}
			return act.at(t, targets);
		}, () -> {
			o.closed = true;
			OPEN.remove(o);
			stopFx(level, id);
			if (end != null) end.run();
		});
		return o;
	}

	static void effect(LivingEntity e, Holder<MobEffect> effect, int ticks, int amplifier) {
		e.addEffect(new MobEffectInstance(effect, ticks, amplifier, false, false));
	}

	private static Vec3 ahead(ServerPlayer p) {
		return Spells.flat(p);
	}

	/** c = how long the key was held, 0 to 1. */
	static void cast(ServerPlayer p, Spell s, float c) {
		share = c;
		switch (s) {
			case DOMAIN_VOID -> infinite(p);
			case DOMAIN_SHRINE -> shrine(p);
			case DOMAIN_BLOOD -> sea(p);
			case DOMAIN_SHADOWS -> shadows(p);
			case DOMAIN_CATACLYSM -> cataclysm(p);
			case DOMAIN_PALACE -> palace(p);
			case DOMAIN_COURT -> court(p);
			case DOMAIN_STAIRS -> stairs(p);
			case DOMAIN_MATRIX -> matrix(p);
			default -> throw new IllegalStateException(s + " is no domain");
		}
	}

	private static void infinite(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		float r = size(p, Spell.DOMAIN_VOID);
		boolean awake = awake(p, Spell.DOMAIN_VOID);
		sound(level, c, SoundEvents.END_PORTAL_SPAWN, 2, 0.6F);
		open(p, Spell.DOMAIN_VOID, ahead(p), r, 220, true, (t, targets) -> {
			if (t < 12) return true;
			if (t % 20 == 0) {
				effect(p, MobEffects.SPEED, 40, 1);
				effect(p, MobEffects.STRENGTH, 40, 1);
				effect(p, MobEffects.NIGHT_VISION, 260, 0);
			}
			for (LivingEntity e : targets) {
				// too much information: the mind stops, and takes a while to come back
				effect(e, MobEffects.SLOWNESS, 10, 9);
				effect(e, MobEffects.WEAKNESS, 10, 9);
				if (t % 20 == 0) {
					effect(e, MobEffects.BLINDNESS, 60, 0);
					effect(e, MobEffects.NAUSEA, 120, 0);
					hit(p, e, 6);
				}
				if (e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); }
				move(e, new Vec3(0, Math.min(0, e.getDeltaMovement().y), 0));
			}
			for (Projectile pr : level.getEntitiesOfClass(Projectile.class, AABB.ofSize(c, r * 2, r * 2, r * 2))) if (pr.getOwner() != p) move(pr, Vec3.ZERO);
			return true;
		}, () -> {
			if (!p.isAlive()) return;
			for (LivingEntity e : Engine.around(p, c, r)) {
				// unlimited: no mind comes back from it
				if (awake) execute(p, e, true);
				else hit(p, e, 40);
				effect(e, MobEffects.SLOWNESS, 120, 2);
			}
			fx(level, FxKind.SHOCKWAVE, newFx(), null, c.add(0, 2, 0), Vec3.ZERO, r, Spell.DOMAIN_VOID.color, 0, 14);
			sound(level, c, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 3, 0.5F);
		});
	}

	/** No barrier: in exchange, wider, and what its master casts inside is twice as strong (see Engine.hit). */
	private static void shrine(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position(), back = ahead(p).scale(-1);
		RandomSource rnd = p.getRandom();
		float r = size(p, Spell.DOMAIN_SHRINE);
		boolean awake = awake(p, Spell.DOMAIN_SHRINE);
		sound(level, c, SoundEvents.WITHER_SPAWN, 1.5F, 0.6F);
		open(p, Spell.DOMAIN_SHRINE, back, r, 220, false, (t, targets) -> {
			if (t < 20) return true;
			if (t % 20 == 0) {
				effect(p, MobEffects.SPEED, 40, 1);
				effect(p, MobEffects.STRENGTH, 40, 1);
			}
			if (t % 5 == 0) {
				int n = 0;
				for (LivingEntity e : targets) {
					if (n++ >= 40) break;
					hit(p, e, 4.5F);
					effect(e, MobEffects.SLOWNESS, 20, 3);
					fx(level, FxKind.SLASH_HIT, newFx(), null, e.getBoundingBox().getCenter(), Vec3.ZERO, e.getBbHeight() * 1.3F, 0xFFFFD0D0, 0, 7);
				}
			}
			if (t % 4 == 0) for (int m = 0; m < 1 + r / 25; m++) {
				double a = rnd.nextDouble() * Math.PI * 2, dist = 6 + rnd.nextDouble() * (r - 6);
				int x = (int) Math.floor(c.x + Math.cos(a) * dist), z = (int) Math.floor(c.z + Math.sin(a) * dist);
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				if (Math.abs(y - c.y) < r) {
					Vec3 cut = new Vec3(Math.cos(a * 7), 0, Math.sin(a * 7));
					// a trench, not a round hole; the shrine side stays whole
					if (cut.lengthSqr() > 0 && new Vec3(x - c.x, 0, z - c.z).normalize().dot(back) < 0.8)
						for (int k = -3; k <= 3; k++) carve(p, new Vec3(x + 0.5, y - 0.3, z + 0.5).add(cut.scale(k)), 1.1, false);
				}
				sound(level, new Vec3(x, y, z), SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F + rnd.nextFloat());
			}
			return true;
		}, () -> { if (awake && p.isAlive()) inferno(p, c, r); });
	}

	/** Awakened shrine: what was cut to pieces burns. */
	private static void inferno(ServerPlayer p, Vec3 c, float r) {
		ServerLevel level = p.level();
		for (LivingEntity e : Engine.around(p, c, r)) {
			hit(p, e, 60);
			e.igniteForSeconds(8);
			fx(level, FxKind.BLAST, newFx(), null, e.getBoundingBox().getCenter(), Vec3.ZERO, 4, Spell.KATON.color, 0, 16);
		}
		for (int i = 0; i < 3; i++) {
			int k = i;
			later(p, k * 4, () -> fx(level, FxKind.SHOCKWAVE, newFx(), null, c.add(0, 1 + k, 0), Vec3.ZERO, r * (1 + k * 0.1F), Spell.KATON.color, 0, 22));
		}
		Spells.scatterFire(p, c, (int) (r * 0.7F), 60);
		sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 5, 0.5F);
	}

	/** Waist-deep in blood: everybody inside bleeds, and what they lose goes to its master. */
	private static void sea(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		boolean awake = awake(p, Spell.DOMAIN_BLOOD);
		float r = size(p, Spell.DOMAIN_BLOOD);
		sound(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 4, 0.4F);
		sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 4, 0.5F);
		open(p, Spell.DOMAIN_BLOOD, ahead(p), r, 320, true, (t, targets) -> {
			if (t < SPREAD) return true;
			if (t % 10 == 0) {
				float drunk = 0;
				for (LivingEntity e : targets) {
					effect(e, MobEffects.SLOWNESS, 30, 2);
					Blood.bleed(p, e, 60);
					if (hit(p, e, 5)) drunk += 0.8F;
					fx(level, FxKind.DRIP, newFx(), p, e.getBoundingBox().getCenter(), Vec3.ZERO, 1, Art.SANG.color, 0, 16);
				}
				p.heal(Math.min(5, drunk));
			}
			if (t % 20 == 0) effect(p, MobEffects.STRENGTH, 40, 1);
			if (t % 40 == 20) sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 4, 0.6F);
			return true;
		}, () -> {
			if (!awake || !p.isAlive()) return;
			// the tide: all the blood rises at once
			for (LivingEntity e : Engine.around(p, c, r)) {
				hit(p, e, 70);
				move(e, new Vec3(0, 0.9, 0));
				fx(level, FxKind.SPIKE, newFx(), null, e.position(), Vec3.ZERO, new Vec3(0, 1, 0), 2.2F, 0xFFA00818, 0, 24);
			}
			sound(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 5, 0.5F);
		});
	}

	/** Shadows nothing can kill. No barrier: in exchange, no energy at all for the enemies inside. */
	private static void shadows(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		float r = size(p, Spell.DOMAIN_SHADOWS);
		int life = 400;
		sound(level, c, SoundEvents.WARDEN_EMERGE, 3, 0.6F);
		List<Servants.Servant> army = new ArrayList<>();
		List<String> own = new ArrayList<>(Servants.souls(p).shadows());
		int beasts = awake(p, Spell.DOMAIN_SHADOWS) ? 2 : 0;
		for (int i = 0; i < beasts; i++) own.addFirst("minecraft:ravager");
		open(p, Spell.DOMAIN_SHADOWS, ahead(p), r, life, false, (t, targets) -> {
			if (t < SPREAD) return true;
			if (t % 5 == 0 && army.size() < 14 && t < 120) {
				double a = p.getRandom().nextDouble() * Math.PI * 2, d = 4 + p.getRandom().nextDouble() * 10;
				String type = army.size() < own.size() ? own.get(army.size()) : army.size() % 3 == 0 ? "minecraft:zombie" : "minecraft:wither_skeleton";
				Servants.Servant s = Servants.summon(p, type, c.add(Math.cos(a) * d, 0, Math.sin(a) * d), FxKind.SHADOW, army.size() < beasts ? 2.5F : 1.3F, true);
				if (s != null) {
					army.add(s);
					if (army.size() == 1) Servants.follow(p, army, false, life - t);
				}
			}
			if (t % 20 == 0) {
				effect(p, MobEffects.RESISTANCE, 40, 1);
				effect(p, MobEffects.REGENERATION, 60, 1);
				for (LivingEntity e : targets) effect(e, MobEffects.DARKNESS, 60, 0);
			}
			for (LivingEntity e : targets) if (e instanceof ServerPlayer q) data(q).energy = Math.min(data(q).energy, 1);
			return true;
		}, () -> new ArrayList<>(army).forEach(Servants::vanish));
	}

	/** Every technique for free and without waiting (Engine.free), except the domain itself. */
	private static void cataclysm(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		sound(level, c, SoundEvents.END_PORTAL_SPAWN, 2, 1.2F);
		sound(level, c, SoundEvents.TRIDENT_THUNDER.value(), 3, 0.7F);
		Data d = data(p);
		boolean awake = awake(p, Spell.DOMAIN_CATACLYSM);
		open(p, Spell.DOMAIN_CATACLYSM, ahead(p), size(p, Spell.DOMAIN_CATACLYSM), 300, true, (t, targets) -> {
			if (t < SPREAD) return true;
			d.flow = true;
			if (awake && t % 30 == 0) elements(p, targets, t / 30 % 3);
			if (t == SPREAD) {
				for (Spell s : Spell.ALL) if (!s.domain()) d.cooldowns[s.ordinal()] = 0;
				for (LivingEntity e : targets) {
					for (MobEffectInstance m : new ArrayList<>(e.getActiveEffects()))
						if (m.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) e.removeEffect(m.getEffect());
					if (e instanceof ServerPlayer q) data(q).energy = (float) Math.ceil(data(q).energy / 2);
				}
			}
			if (t % 20 == 0) {
				effect(p, MobEffects.SPEED, 40, 1);
				effect(p, MobEffects.STRENGTH, 40, 1);
				effect(p, MobEffects.REGENERATION, 60, 1);
				effect(p, MobEffects.HEALTH_BOOST, 60, 2);
				effect(p, MobEffects.NIGHT_VISION, 260, 0);
			}
			return true;
		}, () -> d.flow = open(p, Spell.DOMAIN_CATACLYSM));
	}

	/** Awakened cataclysm: lightning, then fire, then earth, on everybody. */
	private static void elements(ServerPlayer p, List<LivingEntity> targets, int which) {
		int shown = 0;
		for (LivingEntity e : targets) {
			hit(p, e, 14);
			if (which == 1) e.igniteForSeconds(5);
			else if (which == 2) move(e, new Vec3(0, 0.9, 0));
			if (shown++ >= 12) continue;
			if (which == 0) Avatar.lightning(p.level(), e.position());
			else fx(p.level(), FxKind.BLAST, newFx(), null, e.position(), Vec3.ZERO, 2.5F, which == 1 ? Spell.FIRE.color : Spell.EARTH.color, 0, 12);
		}
		if (!targets.isEmpty()) sound(p.level(), p.position(), which == 1 ? SoundEvents.FIRECHARGE_USE : SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
	}

	/** The victims choke in the void; nobody can touch the master of the palace. */
	private static void palace(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		Data d = data(p);
		sound(level, c, SoundEvents.END_PORTAL_SPAWN, 2, 0.5F);
		float r = size(p, Spell.DOMAIN_PALACE);
		boolean awake = awake(p, Spell.DOMAIN_PALACE);
		open(p, Spell.DOMAIN_PALACE, ahead(p), r, 240, true, (t, targets) -> {
			if (t < SPREAD) return true;
			d.untouchable = true;
			for (LivingEntity e : targets) {
				e.stopFallFlying();
				// nothing to stand on: they drift
				Vec3 v = e.getDeltaMovement();
				move(e, new Vec3(v.x * 0.4, e.getY() < c.y + 1.5 ? 0.06 : -0.01, v.z * 0.4));
				if (t % 10 == 0) hitVoid(p, e, 6);
			}
			if (t % 30 == 0) sound(level, c, SoundEvents.PORTAL_AMBIENT, 2, 0.5F);
			return true;
		}, () -> {
			d.untouchable = open(p, Spell.DOMAIN_PALACE);
			if (!awake || !p.isAlive()) return;
			// the palace falls on those who are still floating in it
			for (LivingEntity e : Engine.around(p, c, r)) {
				hitVoid(p, e, 60);
				move(e, new Vec3(0, -2, 0));
			}
			fx(level, FxKind.SHOCKWAVE, newFx(), null, c.add(0, 1, 0), Vec3.ZERO, r, Spell.DOMAIN_PALACE.color, 0, 16);
			sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5F);
		});
	}

	/** Whoever attacked the caster, or is about to. In creative nobody attacks: monsters are guilty by nature. */
	private static boolean guilty(ServerPlayer p, LivingEntity t) {
		if (p instanceof Ghost) return true;
		return data(p).foes.contains(t.getUUID()) || t instanceof Mob m && m.getTarget() == p || p.isCreative() && foe(p, t);
	}

	/**
	 * Eight seconds of hearing, three once awakened, then the verdict. Alone: death, or the caster pays for the false accusation.
	 * Several: the guilty die, the others stay in the arena, slowed and weakened. A requiem falls at once.
	 */
	private static void court(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		boolean awake = awake(p, Spell.DOMAIN_COURT);
		// awakened, the judge no longer hesitates, nor pays for a mistake
		int verdict = awake ? 60 : 160;
		sound(level, c, SoundEvents.BELL_BLOCK, 4, 0.6F);
		open(p, Spell.DOMAIN_COURT, ahead(p), size(p, Spell.DOMAIN_COURT), 420, true, (t, targets) -> {
			if (t < SPREAD) return true;
			if (data(p).requiem != null) data(p).requiem.run();
			if (t % 20 == 0) {
				effect(p, MobEffects.SPEED, 40, 1);
				effect(p, MobEffects.REGENERATION, 60, 1);
				effect(p, MobEffects.HEALTH_BOOST, 60, 2);
				effect(p, MobEffects.SATURATION, 20, 0);
				effect(p, MobEffects.STRENGTH, 40, 1);
				effect(p, MobEffects.NIGHT_VISION, 260, 0);
				for (LivingEntity e : targets) {
					effect(e, MobEffects.SLOWNESS, 40, 2);
					effect(e, MobEffects.WEAKNESS, 40, 1);
				}
			}
			if (t < verdict) {
				if (t % 40 == 0) sound(level, c, SoundEvents.WOOD_HIT, 3, 0.5F);
				return true;
			}
			// animals are only judged when there is nobody else
			List<LivingEntity> accused = targets.stream().filter(e -> foe(p, e)).toList();
			if (accused.isEmpty()) accused = targets;
			if (accused.isEmpty()) return false;
			if (t > verdict) return true;
			for (int i = 0; i < 2; i++) later(p, i * 5, () -> sound(level, c, SoundEvents.ANVIL_LAND, 1.5F, 0.6F));
			int condemned = 0;
			for (LivingEntity e : accused) {
				if (!guilty(p, e)) continue;
				condemned++;
				fx(level, FxKind.VERDICT, newFx(), null, e.position(), Vec3.ZERO, Math.max(1, e.getBbWidth()), Spell.DOMAIN_COURT.color, 0, 24);
				execute(p, e, true);
			}
			boolean alone = accused.size() == 1;
			p.sendOverlayMessage(Component.translatable(condemned > 0 ? "zenkai.guilty" : alone ? awake ? "zenkai.acquitted" : "zenkai.innocent" : "zenkai.arena"));
			if (!alone) return true;
			if (condemned == 0 && !awake && !(p instanceof Ghost) && !p.isCreative()) {
				data(p).energy = 0;
				p.setHealth(Math.max(0.5F, p.getHealth() * 0.01F));
				effect(p, MobEffects.SLOWNESS, 200, 3);
				fx(level, FxKind.VERDICT, newFx(), null, p.position(), Vec3.ZERO, 1, 0xFFFF3030, 0, 24);
			}
			return false;
		}, null);
	}

	/** Blocks per second on foot. Mobs apply their speed twice, once as a wish and once as a limit. */
	static double pace(LivingEntity e) {
		double s = e.getAttributeValue(Attributes.MOVEMENT_SPEED);
		return e instanceof Player ? 43.17 * s : 43.17 * s * s;
	}

	/** The slower ones die on the stairs; those faster than the caster are nailed to the ground, unless the stairs are awake. */
	private static void stairs(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		// judged on the way in, before the boost of the domain
		double own = pace(p);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 3, 1.4F);
		Set<LivingEntity> judged = new HashSet<>(), fast = new HashSet<>();
		boolean awake = awake(p, Spell.DOMAIN_STAIRS);
		open(p, Spell.DOMAIN_STAIRS, ahead(p), size(p, Spell.DOMAIN_STAIRS), 300, true, (t, targets) -> {
			if (t < SPREAD) return true;
			if (t % 20 == 0) {
				effect(p, MobEffects.SPEED, 40, 3);
				effect(p, MobEffects.NIGHT_VISION, 260, 0);
			}
			if (t >= 40 && t % 5 == 0) for (LivingEntity e : targets) {
				if (!judged.add(e)) continue;
				if (!awake && pace(e) > own) { fast.add(e); continue; }
				fx(level, FxKind.VERDICT, newFx(), null, e.position(), Vec3.ZERO, Math.max(1, e.getBbWidth()), Spell.DOMAIN_STAIRS.color, 0, 24);
				sound(level, e.position(), SoundEvents.FIREWORK_ROCKET_TWINKLE, 2, 1.5F);
				execute(p, e, true);
				break;
			}
			for (LivingEntity e : targets) if (fast.contains(e)) effect(e, MobEffects.SLOWNESS, 20, 6);
			if (t % 200 == 60) for (LivingEntity e : targets) {
				Avatar.lightning(level, e.position());
				hit(p, e, 25);
			}
			return true;
		}, null);
	}

	/** Thirty seconds of absolute power, then a minute in adventure mode to pay for it, except for an awakened digital. */
	private static void matrix(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		Data d = data(p);
		sound(level, c, SoundEvents.BEACON_ACTIVATE, 3, 0.5F);
		sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 2, 1.8F);
		boolean awake = awake(p, Spell.DOMAIN_MATRIX);
		open(p, Spell.DOMAIN_MATRIX, ahead(p), size(p, Spell.DOMAIN_MATRIX), 600, true, (t, targets) -> {
			if (t < SPREAD) return true;
			if (t == SPREAD) {
				d.matrix = true;
				flight(p, FLY_MATRIX, true);
				modifier(p, "matrix", Attributes.BLOCK_BREAK_SPEED, 1000, AttributeModifier.Operation.ADD_VALUE, true);
				p.sendOverlayMessage(Component.translatable("zenkai.matrix"));
			}
			if (t % 20 == 0) {
				p.getFoodData().eat(20, 1);
				p.clearFire();
				// the client counted the blocks it placed: tell it that none was used up
				p.inventoryMenu.sendAllDataToRemote();
			}
			return true;
		}, () -> {
			if (!d.matrix || open(p, Spell.DOMAIN_MATRIX)) return;
			d.matrix = false;
			flight(p, FLY_MATRIX, false);
			modifier(p, "matrix", Attributes.BLOCK_BREAK_SPEED, 1000, AttributeModifier.Operation.ADD_VALUE, false);
			if (awake || p instanceof Ghost || !p.isAlive() || p.isRemoved() || p.isCreative()) return;
			p.sendSystemMessage(Component.translatable("zenkai.matrix_end"));
			Away.begin(p, GameType.ADVENTURE, 1200, false, false);
		});
	}
}
