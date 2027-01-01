package io.github.ismagoat.zenkai;

import com.mojang.authlib.GameProfile;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The sorcerer inside a boss. The techniques are written for a player: this one is never in the world, it stands
 * where the boss stands, and whatever a technique does to its caster goes to the boss. That way an opponent
 * really uses the same techniques as the player.
 */
final class Ghost extends FakePlayer {
	final Boss boss;
	final Art art;
	/** Mastery of its only art. */
	final int mastery;
	/** Where it aims: slower than the eye, so that moving aside is worth it. */
	Vec3 aim = new Vec3(0, 0, 1);
	/** Blows given lately: each one makes the next weaker, so that nothing kills in one go. */
	private float tired;
	/** Health the current domain already took. */
	private float taken;

	Ghost(Boss boss, int mastery) {
		super((ServerLevel) boss.level(), new GameProfile(UUID.randomUUID(), "Zenkai"));
		this.boss = boss;
		this.art = boss.art();
		this.mastery = mastery;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(boss.getMaxHealth());
		sync();
	}

	void sync() {
		setPos(boss.position());
		setYRot(boss.getYRot());
		setXRot(boss.getXRot());
		setYHeadRot(boss.getYHeadRot());
		setOldPosAndRot();
		setOnGround(boss.onGround());
		tickCount = boss.tickCount;
		tired = Math.max(0, tired - 1 / 30F);
	}

	void opens() {
		taken = 0;
	}

	boolean strikes(LivingEntity t) {
		if (boss.foe == null || !t.isAlive() || t.isSpectator()) return false;
		return t == boss.foe ? !boss.foe.isCreative() : Servants.owner(t) == boss.foe;
	}

	/**
	 * A blow of a technique, brought back to what a player can take: the strongest ones are flattened, repeated ones
	 * wear off, and a domain alone never takes more than 60 % of a life.
	 */
	boolean strike(LivingEntity t, float damage, net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> type, boolean pierces) {
		if (!strikes(t) || Engine.inDomain() && Barrier.closed(t)) return false;
		ServerLevel level = level();
		var source = level.damageSources().source(type, boss, boss);
		boolean domain = Engine.inDomain();
		if (domain && taken >= t.getMaxHealth() * 0.6F) return false;
		float raw = Math.min(24, 2.4F * (float) Math.sqrt(damage)) * (0.65F + 0.017F * mastery) * (float) Math.pow(0.72, tired);
		if (pierces) raw *= 0.35F;
		raw *= 1 + 0.1F * Engine.data(this).anger;
		// what the player called has no armour: it must last longer than one blast
		if (t != boss.foe) return t.hurtServer(level, source, raw * 0.35F * Config.damage);
		float before = t.getHealth() + t.getAbsorptionAmount();
		boolean done = t.hurtServer(level, source, raw * Config.damage);
		if (done) tired++;
		if (domain) taken += Math.max(0, before - t.getHealth() - t.getAbsorptionAmount());
		return done;
	}

	/** Once the armour did its part: no blow, and no domain as a whole, takes more than 60 % of a life. */
	float limit(LivingEntity t, float damage) {
		float most = t.getMaxHealth() * 0.6F;
		return Math.min(damage, Engine.inDomain() ? Math.max(0, most - taken) : most);
	}

	/** Fists and servants: they wear off too, so that an army around the player is not the end at once. */
	float fists(float damage) {
		float left = damage * (float) Math.pow(0.82, Math.min(6, tired));
		tired += 0.6F;
		return left;
	}

	// ---- what a technique does to its caster ----

	// the constructor of a player already calls some of these: no boss yet
	@Override public boolean isAlive() { return boss == null ? super.isAlive() : boss.isAlive() && !boss.isRemoved(); }
	@Override public float getHealth() { return boss == null ? super.getHealth() : boss.getHealth(); }
	@Override public void setHealth(float health) { if (boss == null) super.setHealth(health); }
	@Override public void heal(float amount) { if (boss != null) boss.heal(amount * boss.getMaxHealth() / 200); }
	@Override public boolean addEffect(MobEffectInstance effect, Entity by) { return boss != null && boss.addEffect(effect, by); }
	@Override public boolean removeEffect(Holder<MobEffect> effect) { return boss != null && boss.removeEffect(effect); }
	@Override public void clearFire() { if (boss != null) boss.clearFire(); }
	@Override public void swing(InteractionHand hand, boolean self) { if (boss != null) boss.swing(hand, true); }
	@Override public Vec3 getDeltaMovement() { return boss == null ? super.getDeltaMovement() : boss.getDeltaMovement(); }
	@Override public void setDeltaMovement(Vec3 speed) {
		if (boss == null) super.setDeltaMovement(speed);
		else { boss.setDeltaMovement(speed); boss.hurtMarked = true; }
	}
	@Override public boolean canHarmPlayer(Player other) { return true; }
	@Override public void onUpdateAbilities() { }

	@Override
	public void teleportTo(double x, double y, double z) {
		boss.teleportTo(x, y, z);
		boss.resetFallDistance();
		sync();
	}

	@Override
	public boolean teleportTo(ServerLevel level, double x, double y, double z, Set<Relative> relative, float yaw, float pitch, boolean camera) {
		boss.setYRot(yaw);
		boss.setYHeadRot(yaw);
		teleportTo(x, y, z);
		return true;
	}
}
