package io.github.ismagoat.zenkai;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * A game mode lent for a while: the real one, and where to come back (dim empty = stay there). Saved with the player,
 * so that leaving the game, a crash or a death never leaves somebody a spectator.
 */
record Away(String mode, String dim, double x, double y, double z, float yaw, float pitch) {
	private static final Codec<Away> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.fieldOf("mode").forGetter(Away::mode), Codec.STRING.fieldOf("dim").forGetter(Away::dim),
		Codec.DOUBLE.fieldOf("x").forGetter(Away::x), Codec.DOUBLE.fieldOf("y").forGetter(Away::y), Codec.DOUBLE.fieldOf("z").forGetter(Away::z),
		Codec.FLOAT.fieldOf("yaw").forGetter(Away::yaw), Codec.FLOAT.fieldOf("pitch").forGetter(Away::pitch)
	).apply(i, Away::new));
	private static final AttachmentType<Away> TYPE = AttachmentRegistry.create(ZenkaiMod.id("away"), b -> b.persistent(CODEC).copyOnDeath());

	static void register() {}

	/** still = held in place, for the victim of a corruption. */
	static void begin(ServerPlayer p, GameType mode, int ticks, boolean comeBack, boolean still) {
		restore(p);
		Vec3 at = p.position();
		p.setAttached(TYPE, new Away(p.gameMode().getName(), comeBack ? p.level().dimension().identifier().toString() : "", at.x, at.y, at.z, p.getYRot(), p.getXRot()));
		p.setGameMode(mode);
		Engine.run(p, ticks, t -> {
			if (still && p.position().distanceToSqr(at) > 1) p.teleportTo(at.x, at.y, at.z);
			return true;
		}, () -> restore(p));
	}

	static void restore(ServerPlayer p) {
		Away a = p.getAttached(TYPE);
		// gone already: it will be done when they come back
		if (a == null || p.isRemoved()) return;
		p.removeAttached(TYPE);
		p.setGameMode(GameType.byName(a.mode, GameType.SURVIVAL));
		Engine.flightAgain(p);
		if (a.dim.isEmpty() || !p.isAlive()) return;
		ServerLevel level = p.level().getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(a.dim)));
		if (level == null) return;
		p.teleportTo(level, a.x, a.y, a.z, Set.of(), a.yaw, a.pitch, true);
		p.resetFallDistance();
		Engine.fx(level, FxKind.SHOCKWAVE, Engine.newFx(), null, new Vec3(a.x, a.y + 1, a.z), Vec3.ZERO, 3, Spell.CORRUPT.color, 0, 12);
	}
}
