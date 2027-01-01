package io.github.ismagoat.zenkai;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The general level of magic, saved with the player and kept on death. Nobody has any before the opening brew; it then
 * grows with what is killed bare-handed. It decides of the reserve of energy, of the fists and of the gestures of close combat.
 * read = arts whose scroll already gave its levels.
 */
public record Magic(float xp, List<String> read) {
	public static final int MAX = 100;
	/** Levels at which something opens. */
	public static final int FISTS = 5, CHAIN = 8, GUARD = 8, KICK = 10, ROLL = 10, BARRIER = 15, SWEEP = 18, SPEED = 25, DOMAIN = 30, COUNTER = 40;
	private static final int[] STEPS = {FISTS, CHAIN, KICK, BARRIER, SWEEP, SPEED, DOMAIN, COUNTER};
	/** Levels given by the scroll of an art, the first time. */
	private static final int SCROLL = 5;
	private static final Codec<Magic> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.FLOAT.fieldOf("xp").forGetter(Magic::xp),
		Codec.STRING.listOf().fieldOf("read").forGetter(Magic::read)
	).apply(i, Magic::new));
	private static final AttachmentType<Magic> TYPE =
		AttachmentRegistry.create(ZenkaiMod.id("magic"), b -> b.persistent(CODEC).copyOnDeath());

	static void register() {}

	public static boolean awake(ServerPlayer p) {
		return Progress.open(p) || p.hasAttached(TYPE);
	}

	/** Experience to reach a level. One point is an ordinary monster: twenty of them for the fifth level. */
	static float total(int level) {
		return level * (level - 1F);
	}

	static int level(float xp) {
		int l = 1;
		while (l < MAX && xp >= total(l + 1)) l++;
		return l;
	}

	/** 0 = the chakras are still closed. */
	static int level(ServerPlayer p) {
		if (p instanceof Ghost g) return g.mastery;
		if (Progress.open(p)) return MAX;
		Magic m = p.getAttached(TYPE);
		return m == null ? 0 : level(m.xp);
	}

	/** Progress towards the next level, 0 to 1. */
	static float next(ServerPlayer p) {
		int l = level(p);
		Magic m = p.getAttached(TYPE);
		return l >= MAX ? 1 : m == null ? 0 : (m.xp - total(l)) / (total(l + 1) - total(l));
	}

	/** Reserve of energy for a level, as a share of the one in the settings: 30 % at first, all of it around 25, three times that at 50, ten times at the top. */
	static float reserve(int level) {
		return 0.3F + 9.7F * (float) Math.pow((Math.max(1, level) - 1) / (MAX - 1.0), 1.8);
	}

	/** Share of a blow that energy running through the body stops by itself: nothing up to 10, three quarters around 60. */
	static float body(int level) {
		return level <= 10 ? 0 : level <= 60 ? 0.78F * (level - 10) / 50F : 0.78F + 0.08F * (level - 60) / 40F;
	}

	/** Health points that come back each second, from level 31: one around 65, two at the top. */
	static float mend(int level) {
		return Math.max(0, level - 30) / 35F;
	}

	/** Damage of a charged fist. */
	static float fist(int level) {
		return level <= FISTS ? 12 : level <= 30 ? 12 + 12 * (level - FISTS) / 25F : 24 + 21 * (level - 30) / 70F;
	}

	/** The brew: from now on there is magic in this body. */
	static void awaken(ServerPlayer p) {
		if (p.hasAttached(TYPE)) return;
		p.setAttached(TYPE, new Magic(0, List.of()));
		Engine.data(p).energy = Progress.maxEnergy(p);
		Progress.title(p, Component.translatable("zenkai.opened").withColor(0x6FB6FF), Component.empty());
		Engine.fx(p.level(), FxKind.SHOCKWAVE, Engine.newFx(), null, p.position().add(0, 1, 0), Vec3.ZERO, 8, 0xFF6FB6FF, 0, 18);
		Engine.fx(p.level(), FxKind.CHARGE, Engine.newFx(), p, p.position(), Vec3.ZERO, 1, 0xFF6FB6FF, 0, 50);
		Engine.sound(p.level(), p.position(), SoundEvents.TOTEM_USE, 0.8F, 0.7F);
		Engine.sound(p.level(), p.position(), SoundEvents.BEACON_ACTIVATE, 1, 1.4F);
	}

	/** Killed bare-handed: the more life it had, the more it teaches. A mob that fights with energy is worth three. */
	static void killed(ServerPlayer p, LivingEntity victim) {
		if (p instanceof Ghost || Progress.open(p) || !p.hasAttached(TYPE)) return;
		gain(p, victim.getMaxHealth() / 20 * (Brawler.is(victim) ? 3 : 1) * Config.mastery);
	}

	private static void gain(ServerPlayer p, float xp) {
		set(p, p.getAttached(TYPE).xp + xp);
	}

	/** Reading a scroll: five levels, once for each art. */
	static void read(ServerPlayer p, Art a) {
		Magic m = p.getAttached(TYPE);
		if (m == null || m.read.contains(a.id)) return;
		List<String> read = new ArrayList<>(m.read);
		read.add(a.id);
		p.setAttached(TYPE, new Magic(m.xp, List.copyOf(read)));
		int l = level(m.xp), to = Math.min(MAX, l + SCROLL);
		// keeps the way already gone to the next level
		float part = l >= MAX ? 0 : (m.xp - total(l)) / (total(l + 1) - total(l));
		set(p, total(to) + part * (to >= MAX ? 0 : total(to + 1) - total(to)));
	}

	static void set(ServerPlayer p, float xp) {
		Magic m = p.getAttachedOrElse(TYPE, new Magic(0, List.of()));
		int before = level(m.xp), after = level(xp);
		p.setAttached(TYPE, new Magic(Math.min(xp, total(MAX)), m.read));
		if (after <= before) return;
		Engine.sound(p.level(), p.position(), SoundEvents.PLAYER_LEVELUP, 0.7F, 1.2F);
		for (int k : STEPS) if (k > before && k <= after)
			p.sendSystemMessage(Component.translatable("zenkai.magic." + k, Component.keybind("key.zenkai.fists"), Component.keybind("key.zenkai.charge")).withStyle(ChatFormatting.AQUA));
	}

	/** For the commands: 0 closes the chakras again. */
	static void force(ServerPlayer p, int level) {
		if (level <= 0) p.removeAttached(TYPE);
		else {
			awaken(p);
			p.setAttached(TYPE, new Magic(0, p.getAttached(TYPE).read));
			set(p, total(level));
		}
	}
}
