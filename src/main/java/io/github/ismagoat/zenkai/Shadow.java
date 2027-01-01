package io.github.ismagoat.zenkai;

import static io.github.ismagoat.zenkai.Engine.*;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** The shadows: taken from the fallen, kept for ever, woken up as an army. */
final class Shadow {
	private Shadow() {}

	static void cast(ServerPlayer p, Spell s, Data d) {
		switch (s) {
			case EXTRACT -> extract(p, d);
			case ARISE -> {
				List<String> list = Servants.souls(p).shadows();
				if (list.isEmpty()) { refund(p, s, "no_shadow"); return; }
				Servants.dismiss(p, FxKind.SHADOW);
				boolean strong = Progress.perk(p, Art.OMBRES, 45);
				Servants.host(p, list, FxKind.SHADOW, strong ? 1.5F : 1, false, false, strong ? 1800 : 1200);
				fx(p.level(), FxKind.SHOCKWAVE, newFx(), null, p.position().add(0, 0.3, 0), Vec3.ZERO, 7, s.color, 0, 16);
				sound(p.level(), p.position(), SoundEvents.WARDEN_EMERGE, 2, 1.2F);
			}
			case DARKNESS -> darkness(p);
			default -> throw new IllegalStateException(s.id);
		}
	}

	/** Those the caster killed around here less than a minute ago. When the army is full, the oldest leaves. */
	private static void extract(ServerPlayer p, Data d) {
		List<String> shadows = new ArrayList<>(Servants.souls(p).shadows());
		int found = 0, room = Progress.perk(p, Art.OMBRES, 40) ? Servants.SHADOWS_MORE : Servants.SHADOWS;
		for (Servants.Corpse c : new ArrayList<>(d.corpses)) {
			if (c.level() != p.level() || c.at().distanceTo(p.position()) > 24 || p.level().getGameTime() - c.time() > 1200) continue;
			d.corpses.remove(c);
			shadows.add(c.type());
			found++;
			fx(p.level(), FxKind.SOUL, newFx(), p, c.at(), Vec3.ZERO, 1, Spell.EXTRACT.color, 0, 30);
		}
		if (found == 0) { refund(p, Spell.EXTRACT, "no_corpse"); return; }
		if (shadows.size() > room) shadows = shadows.subList(shadows.size() - room, shadows.size());
		Servants.setShadows(p, shadows);
		sound(p.level(), p.position(), SoundEvents.WARDEN_HEARTBEAT, 3, 0.7F);
		sound(p.level(), p.position(), SoundEvents.SOUL_ESCAPE.value(), 2, 0.5F);
		p.sendOverlayMessage(Component.translatable("zenkai.shadows", shadows.size(), room));
	}

	/** The sun goes out: everybody but the caster is blind, and monsters lose whoever they were after. */
	private static void darkness(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 c = p.position();
		int id = newFx(), life = p instanceof Ghost ? 160 : 300;
		double r = 50;
		fx(level, FxKind.DARK_SKY, id, p, c, Vec3.ZERO, (float) r, Spell.DARKNESS.color, 0, life);
		sound(level, c, SoundEvents.WARDEN_ROAR, 3, 0.5F);
		Domains.effect(p, MobEffects.NIGHT_VISION, life + 20, 0);
		run(p, life, t -> {
			if (t % 10 != 0) return true;
			for (LivingEntity e : around(p, c, r)) {
				if (t % 40 == 0) Domains.effect(e, MobEffects.BLINDNESS, 80, 0);
				if (!(e instanceof Mob m)) continue;
				// still feels what bumps into it
				if (m.getTarget() != null && m.distanceTo(m.getTarget()) > 2.5) { m.setTarget(null); m.getNavigation().stop(); }
			}
			return true;
		}, () -> stopFx(level, id));
	}
}
