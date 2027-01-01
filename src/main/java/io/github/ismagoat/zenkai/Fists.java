package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import io.github.ismagoat.zenkai.Engine.Data;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Close combat. Once the fists are charged with energy, each click is a gesture, and gestures that land one after the
 * other become chains. A black flash may come out of any of them, by luck; the next one is then likelier.
 */
public final class Fists {
	/** What the client asks for. */
	public static final int TOGGLE = 0, PUNCH = 1, GUARD = 2, ROLL = 3, SIGN = 4;
	private static final int COST = 80, COLOR = 0xFF6FB6FF;
	/** Ticks without a blow after which a chain is forgotten. */
	private static final int PATIENCE = 60;
	private static final double REACH = 3.6;
	private static final float FLASH = 2.5F;
	/** Ticks of a somersault. */
	public static final int FLIP = 14;

	/** A gesture being made. */
	static final class Strike {
		final Hit hit;
		final int ticks;
		/** Tick at which each blow of it lands, at this pace. */
		private final int[] at;
		int t;
		/** It found nobody: the time left is an opening. */
		boolean missed;
		/** Whoever a counter holds. */
		LivingEntity held;

		Strike(Hit hit, float pace) {
			this.hit = hit;
			at = hit.at.clone();
			for (int i = 0; i < at.length; i++) at[i] = Math.max(i == 0 ? 1 : at[i - 1] + 1, Math.round(hit.at[i] * pace));
			ticks = Fists.ticks(hit, pace);
		}

		/** The blow that lands now, -1 if none. */
		int lands() {
			for (int i = 0; i < at.length; i++) if (t == at[i]) return i;
			return -1;
		}

		/** The last of its blows is still to come. */
		boolean before() {
			return at.length > 0 && t < at[at.length - 1];
		}
	}

	/** Share of the time a gesture takes: all of it up to level 10, then shorter and shorter. */
	public static float pace(int level) {
		return level <= 10 ? 1 : level <= 30 ? 1 - 0.4F * (level - 10) / 20F : 0.6F - 0.18F * Math.min(1, (level - 30) / 70F);
	}

	/** How long a gesture lasts at a pace. */
	public static int ticks(Hit h, float pace) {
		return Math.max(h.at.length == 0 ? 1 : h.at.length + 2, Math.round(h.ticks * pace));
	}

	/**
	 * The gesture a chain comes to, its place after it, and whether it went through a sweep. The client asks the same
	 * thing, to show the gesture as soon as the button is pressed. low = sneaking, left = the left hand is empty.
	 */
	public static int[] follow(int level, int chain, boolean swept, boolean low, boolean left) {
		if (low && level >= Magic.SWEEP) {
			// right, left, then low: the third chain
			boolean third = chain == 2;
			return new int[] {Hit.SWEEP.ordinal(), third ? 3 : 0, third ? 1 : 0};
		}
		Hit h = swept ? Hit.QUAD : switch (chain) {
			case 1 -> Hit.LEFT;
			case 2 -> Hit.DOUBLE;
			case 3 -> Hit.KICK;
			case 4 -> Hit.TRIPLE;
			default -> Hit.RIGHT;
		};
		int last = swept ? chain : level < Magic.CHAIN ? 1 : level < Magic.KICK ? 2 : 4;
		// a left hand that holds something does not strike
		if (!left) h = switch (h) {
			case LEFT, DOUBLE -> Hit.RIGHT;
			case TRIPLE, QUAD -> Hit.KICK;
			default -> h;
		};
		return new int[] {h.ordinal(), chain >= last ? 0 : chain + 1, 0};
	}

	private static final Map<UUID, Strike> STRIKES = new HashMap<>();

	private Fists() {}

	static Strike strike(LivingEntity e) {
		return STRIKES.get(e.getUUID());
	}

	static void clear() {
		STRIKES.clear();
	}

	static void cancel(LivingEntity e) {
		if (STRIKES.remove(e.getUUID()) != null) anim(e, null, 0);
	}

	/** pace = share of the usual time; 2 for those who give time to see it coming. */
	static Strike begin(LivingEntity e, Hit h, float pace) {
		Strike s = new Strike(h, pace);
		STRIKES.put(e.getUUID(), s);
		anim(e, h, s.ticks);
		return s;
	}

	static void anim(LivingEntity e, Hit h, int ticks) {
		if (e.level() instanceof ServerLevel level) near(level, e.position(), new Net.Anim(e.getId(), h == null ? -1 : h.ordinal(), ticks,
			e instanceof ServerPlayer p ? data(p).chain | (data(p).swept ? 8 : 0) : 0));
	}

	// ---- input ----

	static void input(ServerPlayer p, int action, int arg) {
		if (!p.isAlive() || p.isSpectator() || p.isSleeping() || Duel.scene(p)) return;
		Data d = data(p);
		int level = Magic.level(p);
		switch (action) {
			case TOGGLE -> {
				if (d.fists) { off(p, d); return; }
				// nothing is said about what is still to be learned
				if (level < Magic.FISTS) return;
				if (!p.getMainHandItem().isEmpty()) { p.sendOverlayMessage(Component.translatable("zenkai.fists.hand")); return; }
				if (!pay(p, COST)) { p.sendOverlayMessage(Component.translatable("zenkai.no_energy")); return; }
				d.fists = true;
				d.chain = d.streak = 0;
				d.fistsFx = newFx();
				aura(p, d);
				modifier(p, "fists", Attributes.MOVEMENT_SPEED, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, level >= Magic.SPEED);
				sound(p.level(), p.position(), SoundEvents.FIRECHARGE_USE, 0.7F, 1.5F);
				sound(p.level(), p.position(), SoundEvents.BEACON_POWER_SELECT, 0.6F, 2);
			}
			case PUNCH -> {
				if (!d.fists) return;
				if (strike(p) == null) next(p, d);
				else d.queued = true;
			}
			case GUARD -> d.bracing = arg != 0;
			case ROLL -> {
				if (level < Magic.ROLL || arg < 0 || arg > 3 || d.roll > 0 || !p.isShiftKeyDown() || p.isPassenger()) return;
				d.roll = 20;
				d.queued = false;
				STRIKES.remove(p.getUUID());
				// the client moves itself when it sees its own gesture
				// in the air it is a somersault: slower, and there is time to aim
				anim(p, Hit.ALL[Hit.ROLL_FRONT.ordinal() + arg], p.onGround() ? Hit.ROLL_FRONT.ticks : FLIP);
				sound(p.level(), p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.6F, 1.7F);
			}
			case SIGN -> {
				// under 0: the hands part
				if (arg < 0) { if (strike(p) == null) anim(p, null, 0); return; }
				if (arg <= Signs.LEFT && level > 0 && d.holding == null) sign(p, arg, Hit.SIGN_UP.ticks);
			}
			default -> { }
		}
	}

	/** One hand sign, seen and heard by everybody around. */
	static void sign(LivingEntity e, int side, int ticks) {
		if (!(e.level() instanceof ServerLevel level)) return;
		STRIKES.remove(e.getUUID());
		anim(e, Hit.sign(side), ticks);
		fx(level, FxKind.SIGN, newFx(), e, e.position(), Vec3.ZERO, 1, COLOR, 0, 9);
		sound(level, e.position(), SoundEvents.WOOL_HIT, 1, 1.5F);
		sound(level, e.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, new float[] {1.5F, 1.25F, 0.9F, 1.1F}[side]);
	}

	static void off(ServerPlayer p, Data d) {
		if (!d.fists) return;
		d.fists = d.queued = false;
		d.chain = d.streak = 0;
		cancel(p);
		stopFx(p.level(), d.fistsFx);
		modifier(p, "fists", Attributes.MOVEMENT_SPEED, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, false);
	}

	private static void aura(ServerPlayer p, Data d) {
		fx(p.level(), FxKind.FISTS, d.fistsFx, p, p.position(), Vec3.ZERO, 1, COLOR, p.tickCount % 1000, p.tickCount % 1000 + 14);
	}

	// ---- tick ----

	static void tick(ServerPlayer p, Data d) {
		if (d.roll > 0) d.roll--;
		if (!d.fists) return;
		// anything in the hand, or a level taken away, and the energy leaves the fists
		if (!p.getMainHandItem().isEmpty() || Magic.level(p) < Magic.FISTS) { off(p, d); return; }
		if (p.tickCount % 10 == 0) aura(p, d);
		Strike s = strike(p);
		if (s != null) d.struck = p.tickCount;
		else if (d.chain > 0 && p.tickCount - d.struck > PATIENCE) d.chain = 0;
		if (s == null) return;
		s.t++;
		if (s.held != null) hold(p, s);
		int blow = s.lands();
		if (blow >= 0) land(p, d, s, blow);
		if (s.t < s.ticks) return;
		STRIKES.remove(p.getUUID());
		if (d.queued) next(p, d);
	}

	/** The gesture the chain has come to. It goes on click after click, whether they land or not. */
	private static void next(ServerPlayer p, Data d) {
		d.queued = false;
		int level = Magic.level(p);
		int[] now = follow(level, d.chain, d.swept, p.isShiftKeyDown(), p.getOffhandItem().isEmpty());
		Hit h = Hit.ALL[now[0]];
		d.chain = now[1];
		d.swept = now[2] != 0;
		d.struck = p.tickCount;
		begin(p, h, pace(level));
		p.causeFoodExhaustion(0.05F);
		sound(p.level(), p.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.6F, h.combo ? 0.8F : 1.3F);
		// a step towards an enemy just out of reach
		if (h == Hit.SWEEP || !p.onGround()) return;
		LivingEntity t = aimEntity(p, REACH + 2.4, 0.4);
		if (t == null || t.distanceTo(p) < REACH - 1) return;
		Vec3 to = t.position().subtract(p.position()).horizontal();
		if (to.lengthSqr() > 1e-4) move(p, to.normalize().scale(0.55).add(0, p.getDeltaMovement().y, 0));
	}

	/** Held at arm's length until the other hand comes. */
	private static void hold(ServerPlayer p, Strike s) {
		LivingEntity t = s.held;
		if (!t.isAlive() || t.level() != p.level() || !s.before()) return;
		Vec3 at = p.position().add(flat(p).scale(1.1));
		Vec3 pull = at.subtract(t.position());
		if (pull.lengthSqr() < 25) move(t, pull.scale(0.45));
	}

	private static Vec3 flat(ServerPlayer p) {
		Vec3 v = look(p).horizontal();
		return v.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : v.normalize();
	}

	/** Those standing in front, close: for the gestures that catch more than one. */
	private static List<LivingEntity> front(ServerPlayer p, double reach, double width) {
		Vec3 dir = flat(p), o = p.position();
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach, 1, reach), t -> {
			if (!foe(p, t)) return false;
			Vec3 to = t.position().subtract(o).horizontal();
			return to.length() < reach + t.getBbWidth() / 2 && (to.lengthSqr() < 0.5 || to.normalize().dot(dir) > width);
		});
	}

	private static void land(ServerPlayer p, Data d, Strike s, int blow) {
		LivingEntity first = s.held != null ? s.held : aimEntity(p, REACH, 0.45);
		if (first != null && (!first.isAlive() || !canHit(p, first) || first.distanceTo(p) > 6)) first = null;
		Hit part = s.hit.part(blow);
		boolean last = blow == s.hit.at.length - 1;
		List<LivingEntity> others = part == Hit.SWEEP ? front(p, 3, 0.1) : part == Hit.TATSU ? front(p, 3.4, -1.1) : s.hit.combo && s.held == null && last ? front(p, 3, 0.5) : List.of();
		if (first == null && !others.isEmpty()) first = others.getFirst();
		if (blow > 0) sound(p.level(), p.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.6F, 1.1F);
		if (first == null) {
			// a blow in the air is an opening, and ends a run of black flashes
			if (last) s.missed = true;
			d.streak = 0;
			sound(p.level(), p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.4F);
			return;
		}
		Strike his = strike(first);
		if (his != null && his.missed && !his.hit.combo && !s.hit.combo && Magic.level(p) >= Magic.COUNTER) { counter(p, d, first, his); return; }
		blow(p, d, first, s.hit, blow, 1, true);
		for (LivingEntity o : others) if (o != first) blow(p, d, o, s.hit, blow, 0.5F, false);
	}

	/** main = the one aimed at: only that one may start a black flash. */
	private static void blow(ServerPlayer p, Data d, LivingEntity t, Hit whole, int blow, float part, boolean main) {
		ServerLevel level = p.level();
		Hit h = whole.part(blow);
		boolean last = blow == whole.at.length - 1, finish = whole.combo && last;
		// one chance for a click, however many blows it is made of
		main &= last;
		boolean flash = main && p.getRandom().nextFloat() < luck(p, d.streak);
		if (main) d.streak = flash ? d.streak + 1 : 0;
		// what strengthens an ordinary punch strengthens this one too
		float extra = (float) Math.max(0, p.getAttributeValue(Attributes.ATTACK_DAMAGE) - p.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
		float damage = (Magic.fist(Magic.level(p)) + extra) * whole.power[blow] * part * Config.damage * (flash ? FLASH : 1);
		Vec3 at = t.getBoundingBox().getCenter(), dir = flat(p);
		t.invulnerableTime = 0;
		p.setLastHurtMob(t);
		boolean done = t.hurtServer(level, p.damageSources().playerAttack(p), damage);
		t.invulnerableTime = 0;
		if (part == 1) touched(p, t);
		if (t instanceof net.minecraft.world.entity.NeutralMob n) n.startPersistentAngerTimer();
		if (!done) return;
		double push = (finish ? 1.1 : switch (h) {
			case RIGHT, LEFT -> 0.12;
			case KICK -> 0.45;
			case SWEEP -> 0.05;
			default -> 0;
		}) * (1 - Math.min(1, t.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
		if (flash) push = Math.max(push, 0.5);
		// chains must be able to go on: the enemy only flies away at the end of one
		move(t, dir.scale(push).add(0, push > 0.8 ? 0.35 : t.onGround() ? 0.05 : t.getDeltaMovement().y, 0));
		if (h == Hit.SWEEP && !(t instanceof Boss b && !b.trips())) stun(t, 25);
		Vec3 hit = at.subtract(dir.scale(t.getBbWidth() * 0.5)).add(0, h == Hit.SWEEP ? -t.getBbHeight() * 0.4 : t.getBbHeight() * 0.15, 0);
		// each gesture has its own mark and its own sound: one knows what one has just done
		int look = finish ? 4 : h == Hit.LEFT ? 1 : h == Hit.KICK || h == Hit.TATSU ? 2 : h == Hit.SWEEP ? 3 : 0;
		fx(level, FxKind.IMPACT, newFx(), null, hit, dir, new Vec3(look, 0, 0), finish ? 1.7F : look == 2 ? 1.3F : 0.9F, COLOR, 0, finish ? 9 : 6);
		switch (look) {
			case 0 -> sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 1.25F);
			case 1 -> sound(level, at, SoundEvents.PLAYER_ATTACK_STRONG, 1.2F, 0.95F);
			case 2 -> sound(level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.4F, 0.9F);
			case 3 -> sound(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.6F);
			default -> {
				sound(level, at, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5F, 0.6F);
				sound(level, at, SoundEvents.PLAYER_ATTACK_CRIT, 1.2F, 0.6F);
				sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 0.35F, 1.7F);
			}
		}
		if (!flash) return;
		fx(level, FxKind.BLACK_FLASH, newFx(), p, at, look(p), 2.6F + 0.2F * Math.min(5, d.streak), Spell.BLACK_FLASH.color, 0, 14);
		if (d.streak > 1) fx(level, FxKind.STREAK, newFx(), null, at.add(0, t.getBbHeight() * 0.5, 0), Vec3.ZERO, d.streak, Spell.BLACK_FLASH.color, 0, 34);
		sound(level, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5F, 0.7F);
		sound(level, at, SoundEvents.TRIDENT_THUNDER.value(), 1.2F, 1.4F);
	}

	/** Chance of a black flash after so many in a row: rare, and a little less so for the strong. */
	static float luck(ServerPlayer p, int streak) {
		float k = Math.clamp((Magic.level(p) - Magic.FISTS) / (float) (Magic.MAX - Magic.FISTS), 0, 1);
		float l = streak == 0 ? 0.005F + 0.02F * k : (0.04F + 0.12F * k) * (1 + 0.25F * Math.min(streak - 1, 4));
		return streak == 0 && Progress.has(p, Art.TRANCHANT) && Progress.perk(p, Art.TRANCHANT, 40) ? 2 * l : l;
	}

	/** Its legs are gone: it neither walks nor strikes for a moment. */
	private static void stun(LivingEntity t, int ticks) {
		cancel(t);
		Brawler.stun(t, ticks);
		if (t instanceof Boss b) b.stun(ticks);
		Domains.effect(t, MobEffects.SLOWNESS, ticks, 6);
		if (t instanceof ServerPlayer p) data(p).queued = false;
	}

	private static void counter(ServerPlayer p, Data d, LivingEntity t, Strike his) {
		boolean low = his.hit == Hit.SWEEP;
		// a right hand comes from the left as seen from here: the left hand catches it, the right one answers
		Hit h = low ? Hit.TATSU : his.hit == Hit.LEFT ? Hit.COUNTER_LEFT : Hit.COUNTER_RIGHT;
		stun(t, 30);
		d.chain = 0;
		d.queued = false;
		Strike s = begin(p, h, Math.max(0.6F, pace(Magic.level(p))));
		s.held = t;
		d.struck = p.tickCount;
		if (low) move(p, new Vec3(0, 0.42, 0));
		d.noFall = 40;
		sound(p.level(), p.position(), SoundEvents.SHIELD_BLOCK.value(), 1, 0.7F);
		sound(p.level(), p.position(), SoundEvents.ANVIL_LAND, 0.4F, 1.8F);
	}
}
