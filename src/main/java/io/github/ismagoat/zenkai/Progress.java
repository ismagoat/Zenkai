package io.github.ismagoat.zenkai;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Survival progression, saved with the player and kept on death: the mastery of every art learned, and the one
 * used last. All of them can be used together. In creative (or with toutDebloquer) everything is open at full strength.
 * memory = mastery of arts that are no longer known: learning one again gives it back.
 */
public record Progress(String art, Map<String, Float> mastery, Map<String, Float> memory, int version) {
	public static final int MAX = 50;
	/** Mastery from which the second stage of a charge, the destruction, opens. */
	public static final int RUIN_LEVEL = 10;
	/** From here on, a blue tears up the terrain while it is still held. */
	static final int BLUE_RUIN = 20;
	/** Once every technique is known, each art still gets a power of its own at these levels; the last is its awakening. */
	public static final int[] PERKS = {35, 40, 45, 50};
	/** Level at which the domains open, and from which they grow. */
	static final int DOMAIN_LEVEL = 30;
	/** 2 = the general level, 3 = one art for each element, 4 = the blood instead of the spirit. */
	private static final int VERSION = 4;
	private static final Progress NONE = new Progress("", Map.of(), Map.of(), VERSION);
	private static final Codec<Progress> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.fieldOf("art").forGetter(Progress::art),
		Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("mastery").forGetter(Progress::mastery),
		Codec.unboundedMap(Codec.STRING, Codec.FLOAT).optionalFieldOf("memory", Map.of()).forGetter(Progress::memory),
		// absent from the saves made before the general level
		Codec.INT.optionalFieldOf("version", 1).forGetter(Progress::version)
	).apply(i, Progress::new));
	private static final AttachmentType<Progress> TYPE =
		AttachmentRegistry.create(ZenkaiMod.id("progress"), b -> b.persistent(CODEC).copyOnDeath());

	/** Loads the class, so that the attachment exists before any player does. */
	static void register() {
		ServerPlayerEvents.JOIN.register(Progress::startAgain);
	}

	/** What the arts of older worlds became. */
	private static final Map<String, List<Art>> HEIRS = Map.of("esprit", List.of(Art.SANG), "ki", List.of(Art.ENERGIE), "chakra", List.of(Art.FEU, Art.FOUDRE, Art.VENT),
		"avatar", List.of(Art.FEU, Art.FOUDRE, Art.EAU, Art.VENT, Art.TERRE));

	/** Older worlds. Before the general level: the arts are sealed. Before the elements: each heir remembers the mastery of what it comes from. Nothing is lost. */
	private static void startAgain(ServerPlayer p) {
		Progress g = p.getAttached(TYPE);
		if (g == null || g.version >= VERSION) return;
		Map<String, Float> mastery = new HashMap<>(g.mastery), memory = new HashMap<>(g.memory);
		if (!g.art.isEmpty()) mastery.putIfAbsent(g.art, 0F);
		if (g.version < 2) {
			mastery.forEach((a, xp) -> memory.merge(a, xp, Math::max));
			mastery.clear();
			p.sendSystemMessage(Component.translatable("zenkai.sealed").withStyle(ChatFormatting.GOLD));
		}
		HEIRS.forEach((old, heirs) -> {
			Float known = mastery.remove(old), kept = memory.remove(old);
			if (known == null && kept == null) return;
			float xp = Math.max(known == null ? 0 : known, kept == null ? 0 : kept);
			for (Art a : heirs) memory.merge(a.id, xp, Math::max);
			// one of them stays known
			if (known != null) mastery.putIfAbsent(heirs.getFirst().id, memory.remove(heirs.getFirst().id));
		});
		String was = g.art.equals("esprit") ? Art.SANG.id : g.art, art = mastery.containsKey(was) ? was : mastery.isEmpty() ? "" : mastery.keySet().iterator().next();
		p.setAttached(TYPE, new Progress(art, Map.copyOf(mastery), Map.copyOf(memory), VERSION));
	}

	static Progress of(ServerPlayer p) {
		return p.getAttachedOrElse(TYPE, NONE);
	}

	static boolean open(ServerPlayer p) {
		return Config.unlockAll || p.isCreative();
	}

	/** The learned art used last, null if there is none yet. */
	static Art artOf(ServerPlayer p) {
		Art a = Art.byId(of(p).art);
		if (!Engine.data(p).book) return a;
		Art last = Engine.data(p).style;
		return last != null ? last : a != null ? a : Art.INFINI;
	}

	/** Art of the last technique cast. */
	static Art style(ServerPlayer p) {
		return open(p) ? Engine.data(p).style : artOf(p);
	}

	/** Usable: learned for good, or lent by the book of knowledge. */
	static boolean learned(ServerPlayer p, Art a) {
		return owned(p, a) || !(p instanceof Ghost) && Engine.data(p).book;
	}

	/** Learned from its scroll. */
	static boolean owned(ServerPlayer p, Art a) {
		if (p instanceof Ghost g) return g.art == a;
		if (a == Art.BARRIERE) return Magic.level(p) >= Magic.BARRIER;
		if (a == Art.AVATAR) {
			for (Art e : Art.ALL) if (e.kind == Art.Kind.ELEMENT && !owned(p, e)) return false;
			return true;
		}
		Progress g = of(p);
		return g.art.equals(a.id) || g.mastery.containsKey(a.id);
	}

	/** Whether the passive of an art applies: all the learned ones do. With everything open, only that of the last technique. */
	static boolean has(ServerPlayer p, Art a) {
		return open(p) && !(p instanceof Ghost) ? Engine.data(p).style == a : learned(p, a);
	}

	/** A technique was cast. */
	static void used(ServerPlayer p, Art a) {
		Engine.data(p).style = a;
		Progress g = of(p);
		if (g.art.equals(a.id) || !g.mastery.containsKey(a.id)) return;
		Map<String, Float> map = new HashMap<>(g.mastery);
		map.putIfAbsent(g.art, 0F);
		p.setAttached(TYPE, new Progress(a.id, Map.copyOf(map), g.memory, VERSION));
	}

	/** That of an art lent by the book is kept with the memories. */
	private static float xp(ServerPlayer p, Art a) {
		return (owned(p, a) ? of(p).mastery : of(p).memory).getOrDefault(a.id, 0F);
	}

	/** Experience to reach a level, 1 being free. One point is one health point taken from a hostile mob. */
	static float total(int level) {
		return 40F * (level - 1) + 7.5F * (level - 1) * level;
	}

	static int level(float xp) {
		int l = 1;
		while (l < MAX && xp >= total(l + 1)) l++;
		return l;
	}

	/** 0 = not learned. */
	static int level(ServerPlayer p, Art a) {
		if (p instanceof Ghost g) return g.art == a ? Math.max(1, g.mastery) : 0;
		if (open(p)) return MAX;
		if (!learned(p, a)) return 0;
		if (a.single()) return Math.max(1, Magic.level(p) / 2);
		if (a != Art.AVATAR) return level(xp(p, a));
		int sum = 0;
		for (Art e : Art.ALL) if (e.kind == Art.Kind.ELEMENT) sum += level(xp(p, e));
		return sum / 5;
	}

	/** Progress towards the next level, 0 to 1. */
	static float next(ServerPlayer p, Art a) {
		int l = level(p, a);
		return l >= MAX ? 1 : l == 0 || a.single() || a == Art.AVATAR ? 0 : (xp(p, a) - total(l)) / (total(l + 1) - total(l));
	}

	static boolean knows(ServerPlayer p, Spell s) {
		// black flashes only come by luck, out of charged fists; keepers still call them
		if (s == Spell.BLACK_FLASH && !(p instanceof Ghost)) return false;
		if (s.inverted() && !(p instanceof Ghost) && !open(p) && !learned(p, Art.INVERSION)) return false;
		return level(p, s.art) >= s.level && (!s.last() || p instanceof Ghost || Magic.level(p) >= Magic.DOMAIN);
	}

	/** One of the powers of PERKS. */
	static boolean perk(ServerPlayer p, Art a, int level) {
		return level(p, a) >= level;
	}

	static float grown(int level, float from) {
		return from + (1 - from) * (Math.max(1, level) - 1) / (MAX - 1F);
	}

	/** Damage multiplier: 40 % for a beginner. The domains go on growing after that. */
	static float might(ServerPlayer p, Spell s) {
		return grown(s == null ? Magic.level(p) / 2 : level(p, s.art), 0.4F) * (s != null && s.domain() ? domain(p, s) : 1);
	}

	/** Reach and strength of a domain: half as much again at the top. */
	static float domain(ServerPlayer p, Spell s) {
		return 1 + 0.5F * Math.max(0, level(p, s.art) - DOMAIN_LEVEL) / (MAX - DOMAIN_LEVEL);
	}

	/** Share of the cooldown that is left at a level: 60 % at the top. */
	public static float wait(int level) {
		return 1 - 0.4F * (Math.max(1, level) - 1) / (MAX - 1F);
	}

	/** Share of the energy a technique costs: perfect Six Eyes waste nothing. */
	public static float thrift(Spell s, int level) {
		return s.art == Art.INFINI && level >= PERKS[0] ? 0.7F : 1;
	}

	static float thrift(ServerPlayer p, Spell s) {
		return thrift(s, level(p, s.art));
	}

	static float maxEnergy(ServerPlayer p) {
		return Config.maxEnergy * Magic.reserve(Magic.level(p));
	}

	/** Guard: the share of a blow that is stopped, for a general level and an energy. Also what the client shows. */
	public static float guard(int level, float energy) {
		return 0.15F + 0.35F * (Math.max(1, level) - 1) / (Magic.MAX - 1F) + 0.25F * Math.clamp(energy / 1000, 0F, 1F);
	}

	/** Size of the destruction; 0 while it is still locked. */
	static float ruin(ServerPlayer p, Spell s) {
		return level(p, s.art) < RUIN_LEVEL ? 0 : grown(level(p, s.art), 0.4F);
	}

	/** Won, not read: the inversion. */
	static void invert(ServerPlayer p) {
		if (owned(p, Art.INVERSION)) return;
		Progress g = of(p);
		Map<String, Float> map = new HashMap<>(g.mastery);
		if (!g.art.isEmpty()) map.putIfAbsent(g.art, 0F);
		map.put(Art.INVERSION.id, 0F);
		p.setAttached(TYPE, new Progress(g.art, Map.copyOf(map), g.memory, VERSION));
		title(p, Component.translatable("zenkai.art.inversion").withColor(Art.INVERSION.color & 0xFFFFFF), Component.translatable("zenkai.art.inversion.motto"));
		p.sendSystemMessage(Component.translatable("zenkai.inversion.won").withColor(Art.INVERSION.color & 0xFFFFFF));
		Engine.fx(p.level(), FxKind.HEAL, Engine.newFx(), p, p.position(), Vec3.ZERO, 1, Art.INVERSION.color, 0, 40);
		Engine.sound(p.level(), p.position(), SoundEvents.TOTEM_USE, 0.8F, 1.4F);
	}

	/** One more art: those already known stay, with their mastery. */
	static void learn(ServerPlayer p, Art a) {
		Map<String, Float> map = new HashMap<>(of(p).mastery), memory = new HashMap<>(of(p).memory);
		// saves made when only one art could be used: it may not be in the map yet
		if (!of(p).art.isEmpty()) map.putIfAbsent(of(p).art, 0F);
		Float old = memory.remove(a.id);
		map.putIfAbsent(a.id, old == null ? 0F : old);
		p.setAttached(TYPE, new Progress(a.id, Map.copyOf(map), Map.copyOf(memory), VERSION));
		Magic.read(p, a);
		Grimoire.sync(p);
		if (Signs.first(a) != null) Grimoire.show(p, Signs.first(a));
		Engine.data(p).energy = maxEnergy(p);
		title(p, Component.translatable("zenkai.art." + a.id).withColor(a.color & 0xFFFFFF), Component.translatable("zenkai.art." + a.id + ".motto"));
		Engine.fx(p.level(), FxKind.SHOCKWAVE, Engine.newFx(), null, p.position().add(0, 1, 0), Vec3.ZERO, 7, a.color, 0, 14);
		Engine.sound(p.level(), p.position(), SoundEvents.TOTEM_USE, 0.8F, 0.8F);
	}

	/** Put aside, not lost: learned again, it comes back a fifth lower, never less than five levels nor more than ten. */
	static void forget(ServerPlayer p, Art a) {
		Progress g = of(p);
		if (!owned(p, a)) return;
		Map<String, Float> map = new HashMap<>(g.mastery), memory = new HashMap<>(g.memory);
		if (!g.art.isEmpty()) map.putIfAbsent(g.art, 0F);
		int l = level(map.getOrDefault(a.id, 0F));
		map.remove(a.id);
		memory.put(a.id, total(Math.max(1, l - Math.clamp(l / 5, 5, 10))));
		p.setAttached(TYPE, new Progress(g.art.equals(a.id) ? "" : g.art, Map.copyOf(map), Map.copyOf(memory), VERSION));
	}

	/** Mastery comes from fighting: what an art really took from its victim. Harmless animals teach little. */
	static void hurt(ServerPlayer p, Art a, LivingEntity victim, float lost) {
		if (lost <= 0 || p instanceof Ghost || open(p) || a == null || a.single() || !learned(p, a)) return;
		if (a == Art.AVATAR) {
			for (Art e : Art.ALL) if (e.kind == Art.Kind.ELEMENT) hurt(p, e, victim, lost / 5);
			return;
		}
		setXp(p, a, xp(p, a) + lost * Config.mastery * (Engine.hostile(victim) ? 1 : 0.25F));
	}

	static void setXp(ServerPlayer p, Art a, float value) {
		Progress g = of(p);
		int before = level(xp(p, a)), after = level(value);
		boolean own = owned(p, a);
		Map<String, Float> map = new HashMap<>(own ? g.mastery : g.memory);
		map.put(a.id, Math.min(value, total(MAX)));
		p.setAttached(TYPE, own ? new Progress(g.art, Map.copyOf(map), g.memory, VERSION) : new Progress(g.art, g.mastery, Map.copyOf(map), VERSION));
		if (after <= before) return;
		Engine.sound(p.level(), p.position(), SoundEvents.PLAYER_LEVELUP, 0.7F, 1.5F);
		p.sendOverlayMessage(Component.translatable("zenkai.level_up", Component.translatable("zenkai.art." + a.id), after));
		for (Spell s : Spell.ALL)
			if (s.art == a && s.level > before && s.level <= after && (!s.inverted() || learned(p, Art.INVERSION))) opened(p, after, "zenkai.unlocked", Component.translatable("zenkai.spell." + s.id).withColor(s.color & 0xFFFFFF));
		for (int k : PERKS) {
			if (k <= before || k > after) continue;
			if (a.single() || a == Art.AVATAR) continue;
			String id = "zenkai.perk." + a.id + "." + k;
			opened(p, after, k == MAX ? "zenkai.awakened" : "zenkai.perk", Component.translatable(id).withColor(a.color & 0xFFFFFF));
			p.sendSystemMessage(Component.translatable(id + ".desc").withStyle(ChatFormatting.GRAY));
			if (k == MAX) Engine.fx(p.level(), FxKind.SHOCKWAVE, Engine.newFx(), null, p.position().add(0, 1, 0), Vec3.ZERO, 16, a.color, 0, 20);
		}
		if (before < RUIN_LEVEL && after >= RUIN_LEVEL) p.sendSystemMessage(Component.translatable("zenkai.ruin_unlocked").withStyle(ChatFormatting.RED));
	}

	private static void opened(ServerPlayer p, int level, String how, Component what) {
		title(p, Component.translatable("zenkai.level", level), what);
		p.sendSystemMessage(Component.translatable(how, what));
		Engine.sound(p.level(), p.position(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8F, 1);
	}

	static void title(ServerPlayer p, Component title, Component sub) {
		p.connection.send(new ClientboundSetSubtitleTextPacket(sub));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}
}
