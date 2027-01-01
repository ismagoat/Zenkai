package io.github.ismagoat.zenkai;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

/**
 * The keeper of an innate art. In the wild it is peaceful, untouchable, and can be spoken to; it only fights in
 * the arena, against the player who accepted (see Duel), with the techniques of its art (see Moves).
 */
public final class Boss extends PathfinderMob {
	private static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, ZenkaiMod.id("boss"));
	public static final EntityType<Boss> TYPE = EntityType.Builder.<Boss>of(Boss::new, MobCategory.MISC)
		.sized(0.6F, 1.8F).eyeHeight(1.62F).clientTrackingRange(10).updateInterval(2).fireImmune().build(KEY);
	private static final EntityDataAccessor<Integer> ART = SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);
	/** Three days of the game, spent near somebody. */
	private static final int STAY = 72000;

	/** Only during a duel. */
	ServerPlayer foe;
	Ghost ghost;
	private Moves moves;
	/** Beaten once already: it got up again, with twice the life and everything it knows. */
	boolean max;
	private int left = STAY;

	public Boss(EntityType<? extends Boss> type, Level level) {
		super(type, level);
		xpReward = 200;
		setPersistenceRequired();
	}

	static void register() {
		Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY, TYPE);
		FabricDefaultAttributeRegistry.register(TYPE, attributes());
	}

	private static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.MOVEMENT_SPEED, 0.33).add(Attributes.ATTACK_DAMAGE, 6)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.FOLLOW_RANGE, 80).add(Attributes.ARMOR, 4).add(Attributes.STEP_HEIGHT, 1.1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(ART, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 12));
		goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.5));
		goalSelector.addGoal(3, new RandomLookAroundGoal(this));
	}

	public Art art() {
		return Art.ALL[Math.clamp(entityData.get(ART), 0, Art.ALL.length - 1)];
	}

	void setArt(Art a) {
		entityData.set(ART, a.ordinal());
		setCustomName(name(a));
		setCustomNameVisible(true);
	}

	static Component name(Art a) {
		return Component.translatable("zenkai.boss." + a.id).withColor(a.color & 0xFFFFFF);
	}

	/** From now on it fights. level 0 = an opponent without any art. */
	void fight(ServerPlayer p, int level, boolean max) {
		foe = p;
		this.max = max;
		goalSelector.removeAllGoals(g -> true);
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(300 + 14 * level);
		getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(6 + level * 0.16);
		setHealth(getMaxHealth());
		ghost = new Ghost(this, level);
		moves = new Moves(this);
	}

	/** The scene begins: nothing it was doing goes on. */
	void fall() {
		moves.stop();
		Fists.cancel(this);
		Engine.halt(ghost);
		Engine.reset(ghost);
		removeAllEffects();
		max = true;
		setHealth(1);
	}

	void stun(int ticks) {
		if (moves != null) moves.stun(ticks);
	}

	/** Whether a sweep takes its legs: not twice in a row. */
	boolean trips() {
		return moves == null || moves.trips();
	}

	boolean fights(ServerPlayer p) {
		return foe == p && isAlive();
	}

	/** Called by the duel, before the running techniques. */
	void think(boolean started) {
		ghost.sync();
		if (started && isAlive()) moves.tick();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide() || foe != null) return;
		// it waits for whoever comes to speak
		if (tickCount % 5 == 0 && level().getNearestPlayer(this, 8) != null) getNavigation().stop();
		// at home it waits for ever; the ones of older worlds only pass by
		if (hasHome() || --left > 0) return;
		Engine.fx((ServerLevel) level(), FxKind.POOF, Engine.newFx(), null, position(), net.minecraft.world.phys.Vec3.ZERO, 1, art().color, 0, 8);
		discard();
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || foe != null) return InteractionResult.PASS;
		if (player instanceof ServerPlayer p) Duel.meet(p, this);
		return InteractionResult.SUCCESS;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource src, float amount) {
		if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && !src.is(Engine.VOID_DAMAGE)) return super.hurtServer(level, src, amount);
		// one against one, with what each of them calls
		var by = src.getEntity();
		if (foe == null || by == null || by != foe && Servants.owner(by) != foe || !Duel.started(this)) return false;
		Engine.Data d = Engine.data(ghost);
		// Infinity stops everything but the sure hit of a domain
		if (d.untouchable || d.infinity && !Engine.inDomain()) return false;
		if (moves.rolls()) return false;
		if (d.dodge > 0) {
			// each dodge tires it
			d.dodge = Math.max(1, d.dodge - 80);
			End.dodge(ghost);
			return false;
		}
		// techniques were made to raze mountains: the stronger the sorcerer, the better the keeper resists
		boolean spell = src.is(Engine.SPELL_DAMAGE) || src.is(Engine.VOID_DAMAGE);
		float dealt = Math.min(getMaxHealth() * 0.08F, spell ? amount * (0.6F - 0.0065F * ghost.mastery) : amount * (0.35F + 0.65F * Fists.pace(Magic.level(foe))));
		// the game stops at 1024: twice the life is half the wounds
		if (max) dealt *= 0.5F;
		if (moves.guards() && !src.is(Engine.VOID_DAMAGE)) {
			dealt *= 0.4F;
			Engine.sound(level, position(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK.value(), 0.8F, 1.3F);
		}
		if (!super.hurtServer(level, src, dealt)) return false;
		Judgement.struck(ghost, d, foe, Math.min(amount, 40));
		return true;
	}

	@Override public boolean isPushable() { return foe != null; }
	@Override public boolean canBeLeashed() { return false; }
	@Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
	@Override public boolean removeWhenFarAway(double distance) { return false; }
	@Override public void checkDespawn() { }
	@Override public boolean causeFallDamage(double distance, float multiplier, DamageSource src) { return false; }

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		super.addAdditionalSaveData(out);
		out.putString("art", art().id);
		out.putInt("left", left);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		super.readAdditionalSaveData(in);
		Art a = Art.byId(in.getStringOr("art", ""));
		// its art may have changed its name since
		setArt(a != null && a.guarded() ? a : Art.FEU);
		left = in.getIntOr("left", STAY);
	}
}
