package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

/**
 * How a keeper fights. It rushes in and strikes in long chains, goes after whoever it sent flying, guards, rolls away,
 * answers a blow that missed; and between two chains it uses a technique, one at a time, always announced by a gesture. Four stages: full life; half of it, more
 * techniques and stronger ones; up again after its fall, everything it knows and hardly a pause; and half of that life,
 * its domain or its supreme technique again and again.
 */
final class Moves {
	/**
	 * spell null = a plain bolt of energy (wind under 20) or a leap. power = how long a charged one is held.
	 * late = from the second stage; the last technique of an art, from the third.
	 */
	private record Move(String id, Spell spell, float power, double min, double max, int cooldown, int weight, boolean late) {
		boolean last() {
			return spell != null && spell.last();
		}

		int wind() {
			return spell != null && spell.domain() ? 26 : spell != null && spell.charge > 0 ? Math.max(12, Math.round(spell.charge * power)) : 14;
		}
	}

	private final Boss boss;
	private final Ghost g;
	private final Data d;
	private final List<Move> list = new ArrayList<>();
	private final Map<Move, Integer> wait = new HashMap<>();
	private Move now;
	/** Ticks since the gesture began, before the next one, and during which what was cast must be steered. */
	private int t, rest = 60, steer, fx, punch, side = 1, infinity, throwing;
	private final int maxFx = newFx();
	private int stage, stun, guard, roll, blind, above, mood, back;
	/** The chain being given and its place in it; blows lost in a row, chains since the last technique, and how many times it went after its prey. */
	private Hit[] chain = CHAINS[0][0];
	private int step, lost, fought, hunts;
	/** Ticks left of a rush, before the next one, before it may defend itself again, and during which nothing takes its legs. */
	private int rush, rushed, wary, firm;
	/** It wants to fight with its fists; otherwise it keeps its distance. */
	private boolean near = true;
	/** The gestures of the player it already answered, or chose not to. */
	private Fists.Strike seen, missed;
	private static final double REACH = 3.2;
	/** The chains of each stage: one of them, drawn each time. The last gesture sends the player flying. */
	private static final Hit[][][] CHAINS = {
		{{Hit.RIGHT, Hit.LEFT, Hit.RIGHT, Hit.DOUBLE}, {Hit.RIGHT, Hit.LEFT, Hit.DOUBLE, Hit.KICK}, {Hit.LEFT, Hit.RIGHT, Hit.KICK, Hit.DOUBLE}},
		{{Hit.RIGHT, Hit.LEFT, Hit.DOUBLE, Hit.KICK, Hit.TRIPLE}, {Hit.LEFT, Hit.RIGHT, Hit.LEFT, Hit.DOUBLE, Hit.TRIPLE}, {Hit.RIGHT, Hit.LEFT, Hit.SWEEP, Hit.QUAD}},
		{{Hit.RIGHT, Hit.LEFT, Hit.DOUBLE, Hit.KICK, Hit.DOUBLE, Hit.TRIPLE}, {Hit.RIGHT, Hit.LEFT, Hit.SWEEP, Hit.QUAD, Hit.TRIPLE}, {Hit.LEFT, Hit.RIGHT, Hit.KICK, Hit.DOUBLE, Hit.QUAD}},
		{{Hit.RIGHT, Hit.LEFT, Hit.RIGHT, Hit.DOUBLE, Hit.KICK, Hit.TRIPLE, Hit.QUAD}, {Hit.RIGHT, Hit.LEFT, Hit.SWEEP, Hit.QUAD, Hit.DOUBLE, Hit.TRIPLE}, {Hit.DOUBLE, Hit.KICK, Hit.DOUBLE, Hit.SWEEP, Hit.QUAD, Hit.TRIPLE}}};
	/** Share of the usual time, by stage: the first blow can be seen coming, those that follow are quick. */
	private static final float[] FIRST = {1.5F, 1.35F, 1.2F, 1}, NEXT = {1.15F, 1, 0.85F, 0.7F};

	Moves(Boss boss) {
		this.boss = boss;
		this.g = boss.ghost;
		this.d = data(g);
		switch (boss.art()) {
			case INFINI -> {
				add(Spell.RED, 1, 3, 40, 110, 4);
				add(Spell.BLUE, 1, 4, 26, 190, 3);
				add(Spell.INFINITY, 1, 0, 40, 420, 3);
				late(Spell.PURPLE, 1, 6, 45, 320, 3);
				late(Spell.DOMAIN_VOID, 1, 0, 14, 1300, 20);
			}
			case TRANCHANT -> {
				add(Spell.DISMANTLE, 1, 0, 34, 60, 5);
				add(Spell.FLURRY, 1, 3, 30, 130, 3);
				add(Spell.BLACK_FLASH, 1, 0, 3.2, 160, 5);
				add(Spell.CLEAVE, 1, 0, 3.2, 200, 3);
				late(Spell.DISSECTION, 1, 0, 15, 260, 3);
				late(Spell.HEAL, 1, 6, 40, 900, 4);
				late(Spell.DOMAIN_SHRINE, 1, 0, 20, 1300, 20);
			}
			case SANG -> {
				add(Spell.BLOOD_BLADES, 1, 0, 30, 80, 5);
				add(Spell.BLOOD_ARMOR, 1, 0, 40, 800, 2);
				late(Spell.PIERCING_BLOOD, 1, 5, 45, 190, 4);
				late(Spell.DOMAIN_BLOOD, 1, 0, 16, 1300, 20);
			}
			case OMBRES -> {
				add(Spell.ARISE, 1, 0, 40, 900, 6);
				add(Spell.DARKNESS, 1, 0, 40, 600, 2);
				late(Spell.BLACK_LASER, 0.7F, 8, 45, 260, 3);
				late(Spell.DOMAIN_SHADOWS, 1, 0, 18, 1300, 20);
			}
			case END -> {
				add(Spell.LEVITATE, 1, 4, 40, 160, 4);
				add(Spell.BREATH, 1, 3, 40, 220, 3);
				add(Spell.DODGE, 1, 0, 40, 650, 3);
				late(Spell.DOMAIN_PALACE, 1, 0, 13, 1300, 20);
			}
			case JUGEMENT -> {
				add(Spell.MIRROR, 1, 0, 40, 900, 4);
				add(Spell.DEFENSE, 1, 0, 40, 900, 3);
				late(Spell.REQUIEM, 1, 0, 40, 1100, 4);
				late(Spell.DOMAIN_COURT, 1, 0, 14, 1300, 20);
			}
			case LUMIERE -> {
				add(Spell.FLASHBANG, 1, 0, 18, 240, 4);
				add(Spell.HASTE, 1, 0, 40, 600, 3);
				add(Spell.HOLOGRAM, 1, 0, 40, 600, 2);
				late(Spell.LASER, 0.7F, 8, 45, 200, 3);
				late(Spell.DOMAIN_STAIRS, 1, 0, 14, 1300, 20);
			}
			case DIGITAL -> {
				add(Spell.MANIPULATE, 1, 4, 40, 260, 4);
				late(Spell.CORRUPT, 1, 0, 32, 700, 3);
				late(Spell.DOMAIN_MATRIX, 1, 0, 25, 1500, 20);
			}
			case FEU -> {
				add(Spell.FIRE, 0.7F, 0, 12, 140, 4);
				add(Spell.KATON, 1, 5, 40, 130, 5);
				late(Spell.AMATERASU, 1, 4, 40, 400, 3);
				late(Spell.SUN, 1, 8, 60, 700, 8);
			}
			case FOUDRE -> {
				add(Spell.THUNDER, 1, 5, 45, 90, 5);
				add(Spell.CHIDORI, 1, 4, 22, 170, 5);
				late(Spell.KIRIN, 1, 6, 60, 700, 8);
			}
			case EAU -> {
				add(Spell.WAVE, 1, 0, 24, 120, 5);
				add(Spell.WATER_PRISON, 1, 4, 34, 420, 3);
				late(Spell.WATER, 1, 6, 40, 700, 3);
				late(Spell.TSUNAMI, 1, 4, 60, 700, 8);
			}
			case VENT -> {
				add(Spell.WIND, 1, 0, 16, 120, 4);
				add(Spell.RASENGAN, 1, 4, 18, 150, 5);
				late(Spell.SHINRA_TENSEI, 1, 0, 16, 300, 5);
				late(Spell.RASENSHURIKEN, 1, 6, 60, 700, 8);
			}
			case TERRE -> {
				add(Spell.SPIKES, 1, 0, 18, 110, 5);
				add(Spell.EARTH, 1, 8, 30, 400, 1);
				add(Spell.QUAKE, 1, 0, 17, 220, 4);
				late(Spell.CHIBAKU, 1, 5, 60, 800, 8);
			}
			case ENERGIE, CLONAGE, DEPLACEMENT, AVATAR, INVERSION, BARRIERE -> {
				add(Spell.KI_BLAST, 0.5F, 3, 45, 35, 5);
				add(Spell.TELEPORT, 1, 8, 60, 180, 4);
				add(Spell.KAMEHAMEHA, 1, 7, 45, 240, 3);
				late(Spell.GENKIDAMA, 1, 10, 60, 600, 5);
			}
		}
		// the arts that hardly hurt by themselves get two plain attacks
		if (boss.art().melee) {
			list.add(new Move("bolt", null, 1, 5, 50, 45, 5, false));
			list.add(new Move("leap", null, 1, 4, 16, 110, 5, false));
		}
		List<String> army = List.of("minecraft:wither_skeleton", "minecraft:zombie", "minecraft:vindicator", "minecraft:skeleton", "minecraft:wither_skeleton");
		Servants.give(g, List.of(), army);
		// not everything at once
		for (Move m : list) wait.put(m, m.cooldown / 5);
	}

	private void add(Spell s, float power, double min, double max, int cooldown, int weight) {
		list.add(new Move(s.id, s, power, min, max, cooldown, weight, false));
	}

	private void late(Spell s, float power, double min, double max, int cooldown, int weight) {
		list.add(new Move(s.id, s, power, min, max, cooldown, weight, true));
	}

	void tick() {
		ServerPlayer foe = boss.foe;
		toggles(g, d);
		if (infinity > 0 && --infinity == 0 && d.infinity) infinity(g, false);
		if (throwing > 0 && --throwing == 0) d.thrown = true;
		wait.replaceAll((m, w) -> Math.max(0, w - 1));
		if (rest > 0 && now == null) rest--;
		if (steer > 0) steer--;
		if (guard > 0) guard--;
		if (back > 0) back--;
		if (roll > 0) roll--;
		if (rushed > 0) rushed--;
		if (wary > 0) wary--;
		if (firm > 0) firm--;
		if (!foe.isAlive() || foe.isSpectator()) { stop(); Fists.cancel(boss); return; }
		stage(boss.max ? 2 : 0);
		if (boss.max && boss.tickCount % 20 == 0) fx(level(), FxKind.MAX, maxFx, g, boss.position(), Vec3.ZERO, stage, boss.art().color, boss.tickCount % 1000, boss.tickCount % 1000 + 26);
		if (stun > 0) { stun--; boss.getNavigation().stop(); return; }
		aim(foe);
		Fists.Strike s = Fists.strike(boss);
		if (s != null) { strike(s, foe); return; }
		if (now != null) { gesture(foe); return; }
		// the breath between two chains begins once the last blow is over
		if (punch > 0) punch--;
		if (guard > 0) { boss.getNavigation().stop(); return; }
		if (roll > 0) return;
		walk(foe);
		if (steer > 0 || answer(foe)) return;
		double dist = boss.distanceTo(foe);
		if (rush > 0 && rush(foe, dist)) return;
		if (rest == 0 && back == 0 && retreat(foe, dist)) return;
		// a technique, even against whoever stays close, but only after a real exchange of blows
		if (rest == 0 && (dist > 6 || fought > (stage < 2 ? 1 : 0) || list.stream().anyMatch(m -> m.last() && ready(m, dist)))) {
			choose(dist);
			if (now != null) return;
		}
		if (punch == 0 && dist < REACH - 0.2 && boss.hasLineOfSight(foe) && g.strikes(foe) && !Domains.silenced(g)) {
			Hit[][] all = CHAINS[stage];
			chain = all[boss.getRandom().nextInt(all.length)];
			step = lost = 0;
			begin();
			return;
		}
		if (near && punch == 0 && rushed == 0 && dist > 3.4 && dist < 14 && boss.onGround() && boss.hasLineOfSight(foe) && !Domains.silenced(g)) hunt(12);
	}

	/** The next gesture of the chain. */
	private void begin() {
		boss.getNavigation().stop();
		Fists.begin(boss, chain[step], (step == 0 ? FIRST : NEXT)[stage]);
		sound(level(), boss.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, chain[step].combo ? 0.6F : 0.8F);
	}

	/** The chain is over. Going after whoever flies away, or a moment to breathe: shorter and shorter. */
	private void over(ServerPlayer foe, boolean met) {
		fought++;
		step = 0;
		if (met && foe.isAlive() && hunts < stage && boss.getRandom().nextFloat() < 0.3F + 0.2F * stage) {
			hunts++;
			punch = 0;
			hunt(16);
			return;
		}
		hunts = 0;
		punch = new int[] {20, 14, 9, 5}[stage] + boss.getRandom().nextInt(8);
	}

	private void hunt(int ticks) {
		rush = ticks;
		rushed = new int[] {70, 50, 34, 24}[stage];
		fx(level(), FxKind.HASTE, newFx(), g, boss.position(), Vec3.ZERO, 1, boss.art().color, 0, ticks);
		sound(level(), boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.6F);
	}

	/** Straight to the player, and the chain starts at the end of it. Returns false once it is there. */
	private boolean rush(ServerPlayer foe, double dist) {
		rush--;
		if (dist < REACH - 0.4 || !boss.hasLineOfSight(foe)) { rush = 0; return false; }
		boss.getNavigation().stop();
		double up = foe.getY() - boss.getY();
		move(boss, flat().scale(Math.min(0.62 + 0.06 * stage, dist - 1.6)).add(0, up > 0.6 ? Math.min(0.42, up * 0.3) : Math.min(0, boss.getDeltaMovement().y), 0));
		return true;
	}

	private boolean ready(Move m, double dist) {
		return wait.get(m) == 0 && (!m.late || stage > 0) && (!m.last() || stage > 1) && dist >= m.min && dist <= m.max;
	}

	/** first = where this life starts from: 0 the first one, 2 the second. */
	private void stage(int first) {
		int want = first + (boss.getHealth() < boss.getMaxHealth() * 0.5F ? 1 : 0);
		if (stage == want) return;
		boolean on = want > stage;
		stage = want;
		if (!on) return;
		rest = step = 0;
		for (Move m : list) if (m.last()) wait.put(m, 0); else if (m.late) wait.put(m, Math.min(wait.get(m), m.cooldown / 4));
		fx(level(), FxKind.SHOCKWAVE, newFx(), null, boss.position().add(0, 1, 0), Vec3.ZERO, 10, boss.art().color, 0, 16);
		sound(level(), boss.position(), SoundEvents.WARDEN_ROAR, 2, 1.2F);
	}

	// ---- fists ----

	void stun(int ticks) {
		stop();
		stun = ticks;
		guard = step = rush = 0;
	}

	boolean trips() {
		if (firm > 0) return false;
		firm = 90;
		return true;
	}

	boolean guards() {
		return guard > 0 && stun == 0;
	}

	boolean rolls() {
		return roll > 3;
	}

	private void strike(Fists.Strike s, ServerPlayer foe) {
		s.t++;
		Vec3 to = foe.position().subtract(boss.position());
		double dist = to.horizontalDistance();
		if (s.held != null && s.before()) move(foe, boss.position().add(flat().scale(1.1)).subtract(foe.position()).scale(0.4));
		// it follows each of its blows: backing away is not enough
		else if (dist > 1.7 && dist < 6 && boss.onGround() && s.before()) move(boss, flat().scale(Math.min(dist - 1.5, (step == 0 ? 0.24 : 0.36) + 0.05 * stage)).add(0, boss.getDeltaMovement().y, 0));
		int blow = s.lands();
		if (blow >= 0) {
			// quicker at each stage, hardly stronger
			float force = 1 + 0.05F * stage;
			boolean met = Brawler.land(level(), boss, s, blow, foe, 9 * force, 2.5F * force, boss.art().color, REACH);
			Hit part = s.hit.part(blow);
			if (met && foe.isAlive()) {
				// it keeps its prey close until the last blow of the chain
				boolean last = blow == s.hit.at.length - 1 && (s.held != null || step == chain.length - 1);
				if (last) move(foe, flat().scale(1.05).add(0, 0.36, 0));
				else if (part == Hit.KICK) move(foe, flat().scale(0.22).add(0, 0.08, 0));
				if (last) {
					fx(level(), FxKind.SHOCKWAVE, newFx(), null, foe.position().add(0, 1, 0), Vec3.ZERO, 3, boss.art().color, 0, 9);
					sound(level(), foe.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5F, 0.6F);
				}
				down(foe);
			}
			lost = met ? 0 : lost + 1;
		}
		if (s.t < s.ticks) return;
		// two blows in the air, and it has to start again
		if (s.held == null && foe.isAlive() && lost < 2 && step < chain.length - 1 && dist < 6.5) { step++; begin(); return; }
		Fists.cancel(boss);
		if (s.held == null) over(foe, lost == 0 && step == chain.length - 1);
		else step = 0;
	}

	private Vec3 flat() {
		Vec3 v = g.aim.horizontal();
		return v.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : v.normalize();
	}

	/** A blow brings down whoever flies. */
	private void down(ServerPlayer foe) {
		if (foe.isCreative() || !foe.getAbilities().flying && !foe.isFallFlying()) return;
		foe.stopFallFlying();
		foe.getAbilities().flying = false;
		foe.onUpdateAbilities();
		move(foe, new Vec3(0, -1.2, 0));
	}

	/** What it does of a blow of the player: cross its arms, roll away, or catch the arm that missed. */
	private boolean answer(ServerPlayer foe) {
		Fists.Strike his = Fists.strike(foe);
		if (his == null || boss.distanceTo(foe) > 4.2 || Domains.silenced(g)) return false;
		float r = boss.getRandom().nextFloat();
		if (his.missed && !his.hit.combo && !his.hit.roll() && his != missed) {
			missed = his;
			if (boss.distanceTo(foe) < 3.4 && r < 0.1F + 0.12F * stage) {
				Fists.cancel(foe);
				data(foe).queued = false;
				Fists.begin(boss, his.hit == Hit.LEFT ? Hit.COUNTER_LEFT : Hit.COUNTER_RIGHT, 1).held = foe;
				sound(level(), boss.position(), SoundEvents.SHIELD_BLOCK.value(), 1, 0.7F);
				return true;
			}
		}
		// against the quickest fists it would do nothing else: once, then it strikes back
		if (his == seen || !his.before() || wary > 0) return false;
		seen = his;
		if (r < 0.18F + 0.04F * stage) {
			guard = 12;
			wary = 60 - 10 * stage;
			punch = 0;
			fx(level(), FxKind.GUARD, newFx(), g, boss.position(), Vec3.ZERO, 1.6F, boss.art().color, 0, 14);
			return true;
		}
		if (r < 0.28F + 0.08F * stage) {
			int way = 1 + boss.getRandom().nextInt(3);
			Vec3 f = flat(), side = new Vec3(f.z, 0, -f.x);
			roll = 9;
			wary = 60 - 10 * stage;
			punch = rushed = 0;
			boss.getNavigation().stop();
			Fists.anim(boss, Hit.ALL[Hit.ROLL_FRONT.ordinal() + way], Hit.ROLL_FRONT.ticks);
			move(boss, (way == 1 ? f.scale(-1) : way == 2 ? side : side.scale(-1)).scale(1.1).add(0, 0.12, 0));
			sound(level(), boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 1.7F);
			return true;
		}
		return false;
	}

	/** Up to whoever stays in the air, or through what hides them. */
	private void reach(ServerPlayer foe) {
		double up = foe.getY() - boss.getY();
		above = up > 3.2 && near ? above + 1 : 0;
		blind = boss.hasLineOfSight(foe) ? 0 : blind + 1;
		if (above > 30 && boss.onGround()) {
			above = -60;
			boolean[] hit = {false};
			sound(level(), boss.position(), SoundEvents.RAVAGER_ROAR, 0.7F, 1.6F);
			run(g, 24, k -> {
				Vec3 to = foe.getBoundingBox().getCenter().subtract(boss.getBoundingBox().getCenter());
				if (to.length() > 2.2) { move(boss, to.normalize().scale(1.2)); return foe.isAlive(); }
				if (hit[0]) return false;
				hit[0] = true;
				boss.swing(InteractionHand.MAIN_HAND, true);
				hit(g, foe, 30);
				down(foe);
				return false;
			}, null);
			steer = 24;
		}
		if (blind > 40) {
			blind = 0;
			Vec3 at = boss.getEyePosition().add(g.aim.scale(1.8));
			boss.swing(InteractionHand.MAIN_HAND, true);
			fx(level(), FxKind.SHOCKWAVE, newFx(), null, at, Vec3.ZERO, 3, boss.art().color, 0, 10);
			sound(level(), at, SoundEvents.GENERIC_EXPLODE.value(), 1, 1.2F);
			carve(g, at, 2.6, false);
		}
	}

	private ServerLevel level() {
		return g.level();
	}

	void stop() {
		if (now != null) stopFx(level(), fx);
		now = null;
		rush = step = 0;
		boss.getNavigation().stop();
	}

	/** Turns towards the player, never at once: beams can be outrun, and a dash can be avoided. */
	private void aim(ServerPlayer foe) {
		Vec3 want = foe.getEyePosition().add(0, -0.4, 0).subtract(boss.getEyePosition()).normalize();
		double max = Math.toRadians(steer > 0 ? 1.8 : now != null && now.spell != null && now.spell.charge > 0 ? 5 : 18);
		double angle = Math.acos(Math.clamp(g.aim.dot(want), -1, 1));
		Vec3 aim = angle <= max ? want : g.aim.lerp(want, max / angle);
		g.aim = aim.lengthSqr() < 1e-3 ? want : aim.normalize();
		boss.setYRot((float) Math.toDegrees(Math.atan2(-g.aim.x, g.aim.z)));
		boss.setXRot((float) -Math.toDegrees(Math.atan2(g.aim.y, g.aim.horizontalDistance())));
		boss.setYHeadRot(boss.getYRot());
		boss.yBodyRot = boss.getYRot();
		g.sync();
	}

	/** Most of the time it comes close to fight; for a moment, it keeps its distance and circles. */
	private void walk(ServerPlayer foe) {
		if (steer > 0) { boss.getNavigation().stop(); return; }
		if (--mood <= 0) {
			near = boss.getRandom().nextFloat() < 0.84F + 0.04F * stage;
			mood = near ? 140 + boss.getRandom().nextInt(100) : 35 + boss.getRandom().nextInt(25);
		}
		reach(foe);
		if (boss.tickCount % (near ? 4 : 8) != 0) return;
		double dist = boss.distanceTo(foe), speed = near ? 1.3 + 0.1 * stage : 1.1;
		if (near && dist > 2 || dist > 16) { boss.getNavigation().moveTo(foe, speed); return; }
		if (near) return;
		if (boss.getRandom().nextInt(8) == 0) side = -side;
		Vec3 out = boss.position().subtract(foe.position()).horizontal();
		out = out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize();
		Vec3 to = foe.position().add(out.scale(dist < 7 ? 12 : 10)).add(new Vec3(-out.z, 0, out.x).scale(5 * side));
		to = Arena.inside(level(), to, 4);
		boss.getNavigation().moveTo(to.x, to.y, to.z, speed);
	}

	private void choose(double dist) {
		boolean silenced = Domains.silenced(g);
		List<Move> can = new ArrayList<>();
		int total = 0;
		for (Move m : list) {
			if (wait.get(m) > 0 || m.late && stage < 1 || m.last() && stage < 2 || dist < m.min || dist > m.max) continue;
			// caught in a domain, only another domain answers
			if (silenced && (m.spell == null || !m.spell.domain())) continue;
			if (m.spell == Spell.HEAL && boss.getHealth() > boss.getMaxHealth() * 0.4F) continue;
			can.add(m);
			total += weight(m);
		}
		if (total == 0) return;
		int n = boss.getRandom().nextInt(total);
		for (Move m : can) if ((n -= weight(m)) < 0) { now = m; break; }
		t = 0;
		fx = newFx();
		boss.getNavigation().stop();
	}

	/** Up again, it wants to end it. */
	private int weight(Move m) {
		return m.last() ? m.weight * 6 : m.weight;
	}

	/** Its supreme technique is ready but asks for room: it leaps back. */
	private boolean retreat(ServerPlayer foe, double dist) {
		if (stage < 2 || !boss.onGround() || Domains.silenced(g) || list.stream().noneMatch(m -> m.last() && wait.get(m) == 0 && dist < m.min)) return false;
		Vec3 out = boss.position().subtract(foe.position()).horizontal();
		out = out.lengthSqr() < 0.01 ? flat().scale(-1) : out.normalize();
		// not into the wall
		Vec3 in = Arena.inside(level(), boss.position().add(out.scale(10)), 4).subtract(boss.position()).horizontal();
		if (in.length() < 6) out = new Vec3(-out.z, 0, out.x).scale(side);
		back = 50;
		near = false;
		mood = 45;
		rush = 0;
		boss.getNavigation().stop();
		Fists.anim(boss, Hit.ROLL_BACK, Hit.ROLL_BACK.ticks);
		move(boss, out.scale(1.7).add(0, 0.42, 0));
		sound(level(), boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.4F);
		return true;
	}

	private void gesture(ServerPlayer foe) {
		Move m = now;
		if (Domains.silenced(g) && (m.spell == null || !m.spell.domain())) { stop(); return; }
		if (t < m.wind()) {
			if (m.spell != null && m.spell.charge > 0) {
				Charged.hold(g, m.spell, fx, m.spell.domain() ? t / (float) m.wind() : m.spell.power(t), t);
				signs(m, t);
			}
			else {
				int color = m.spell == null ? boss.art().color : m.spell.color;
				if (t % 3 == 0) fx(level(), FxKind.HAND_CHARGE, fx, g, boss.position(), Vec3.ZERO, t / 14F, color, t, t + 8);
			}
			t++;
			return;
		}
		stopFx(level(), fx);
		now = null;
		fought = 0;
		wait.put(m, m.last() && stage > 2 ? Math.max(240, m.cooldown / 3) : m.cooldown);
		rest = new int[] {80, 50, 28, 12}[stage] + boss.getRandom().nextInt(16);
		with(m.spell, () -> cast(m, foe));
	}

	/** Its hands make the real signs of an element while it gathers its strength: whoever watches learns them. */
	private void signs(Move m, int t) {
		int[] sides = Signs.of(m.spell);
		if (sides == null) return;
		int each = Math.max(2, (int) (m.wind() * 0.75F / sides.length)), i = t / each;
		if (t % each == 0 && i < sides.length) Fists.sign(boss, sides[i], each + 4);
		else if (t == each * sides.length + 2) Fists.anim(boss, null, 0);
	}

	private void cast(Move m, ServerPlayer foe) {
		Spell s = m.spell;
		if (s == null) {
			if (m.id.equals("bolt")) bolt();
			else leap();
			return;
		}
		if (s.domain()) g.opens();
		switch (s) {
			case INFINITY -> { infinity(g, true); infinity = 130; }
			case BLACK_FLASH -> { if (boss.distanceTo(foe) < 4 && g.strikes(foe)) { boss.swing(InteractionHand.MAIN_HAND, true); Spells.blackFlash(g, foe); } }
			case CLEAVE -> { if (boss.distanceTo(foe) < 4 && g.strikes(foe)) Spells.cleave(g, foe); }
			case MANIPULATE -> { Spells.cast(g, s, d); throwing = 35; }
			default -> {
				if (s.charge > 0) Charged.release(g, s, m.power, 0);
				else Spells.cast(g, s, d);
			}
		}
		steer = switch (s) {
			case KAMEHAMEHA, LASER, BLACK_LASER -> (int) (12 + 58 * m.power);
			case FIRE -> (int) (14 + 56 * m.power);
			case RASENGAN -> 30;
			case CHIDORI -> 23;
			case MANIPULATE -> 36;
			default -> 0;
		};
	}

	private void bolt() {
		int color = boss.art().color;
		boss.swing(InteractionHand.MAIN_HAND, true);
		sound(level(), boss.position(), SoundEvents.BLAZE_SHOOT, 1, 1.3F);
		shoot(g, FxKind.KI, Spells.front(g, 1), g.aim.scale(1.5), 0.45F, color, 45, false, null, (at, x) -> blast(g, at, 2.4, 16, 0.5, 0, color));
	}

	private void leap() {
		Vec3 to = g.aim.horizontal().normalize();
		int id = newFx();
		sound(level(), boss.position(), SoundEvents.RAVAGER_ROAR, 0.7F, 1.6F);
		fx(level(), FxKind.HASTE, id, g, boss.position(), Vec3.ZERO, 1, boss.art().color, 0, 18);
		boolean[] hit = {false};
		run(g, 16, k -> {
			if (k < 12) move(g, to.scale(1.05).add(0, k < 3 ? 0.18 : -0.12, 0));
			if (hit[0] || boss.distanceTo(boss.foe) > 2.4) return true;
			hit[0] = true;
			boss.swing(InteractionHand.MAIN_HAND, true);
			hit(g, boss.foe, 30);
			move(boss.foe, to.scale(1.1).add(0, 0.4, 0));
			sound(level(), boss.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1.5F, 0.7F);
			return true;
		}, () -> stopFx(level(), id));
		steer = 16;
	}
}
