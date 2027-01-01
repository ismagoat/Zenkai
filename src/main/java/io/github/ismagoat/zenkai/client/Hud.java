package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Art;
import io.github.ismagoat.zenkai.Engine;
import io.github.ismagoat.zenkai.Magic;
import io.github.ismagoat.zenkai.Progress;
import io.github.ismagoat.zenkai.ZenkaiMod;
import io.github.ismagoat.zenkai.Spell;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Energy bar, selected spell, screen flashes and the domain title. */
final class Hud {
	static float energy, max = 1000, shown, charge = -1;
	private static float chargeShown, chargeO;
	static int flags;
	/** Mastery of each art, 0 = not learned, and percent of the way to the next level. */
	static int[] levels = new int[Art.ALL.length], next = new int[Art.ALL.length];
	/** Art of the last technique, null if none; open = everything unlocked. */
	static Art art;
	static boolean open = true;
	/** General level, 0 = the chakras are closed, and percent of the way to the next one. */
	static int magic = Magic.MAX, magicNext;
	static int[] cooldowns = new int[Spell.ALL.length];
	private static int flashColor, flashLeft, flashTotal = 1, titleLeft, titleColor;
	private static String title;

	private static final Identifier GUARD = ZenkaiMod.id("textures/spell/guard.png"), FISTS = ZenkaiMod.id("textures/spell/fists.png");

	/** Techniques shown above the bar while they last. */
	private static final Spell[] LASTING = {Spell.INFINITY, Spell.CLEAVE, Spell.DODGE, Spell.MIRROR,
		Spell.DEFENSE, Spell.DOMAIN_MATRIX, Spell.DOMAIN_CATACLYSM, Spell.MANIPULATE, Spell.BARRIER, Spell.BLOOD_ARMOR};
	private static final int[] LASTING_FLAGS = {Engine.FLAG_INFINITY, Engine.FLAG_CLEAVE, Engine.FLAG_DODGE,
		Engine.FLAG_MIRROR, Engine.FLAG_DEFENSE, Engine.FLAG_MATRIX, Engine.FLAG_FLOW, Engine.FLAG_GRAB, Engine.FLAG_SHELL, Engine.FLAG_CREST};

	/** Techniques whose signs were read. */
	static final java.util.Set<Spell> SIGNS = new java.util.HashSet<>();

	private Hud() {}

	/** At least one element is known. */
	static boolean elements() {
		for (Art a : Art.ALL) if (a.kind == Art.Kind.ELEMENT && learned(a)) return true;
		return false;
	}

	/** Whether the signs of a technique can be shown. */
	static boolean signs(Spell s) {
		return open || SIGNS.contains(s) || s == io.github.ismagoat.zenkai.Signs.first(s.art) && learned(s.art);
	}

	static Identifier icon(Spell s) {
		return ZenkaiMod.id("textures/spell/" + s.id + ".png");
	}

	/** Share of a blow the guard stops right now, in percent. */
	static int guard() {
		return Math.round(100 * Progress.guard(magic, energy));
	}

	static Component name(Spell s) {
		return Component.translatable("zenkai.spell." + s.id);
	}

	static boolean knows(Spell s) {
		if (s == Spell.SIGNS) return elements();
		return s != Spell.BLACK_FLASH && (!s.inverted() || open || learned(Art.INVERSION)) && level(s.art) >= s.level && (!s.last() || open || magic >= Magic.DOMAIN);
	}

	static int level(Art a) {
		return open ? Progress.MAX : a.ordinal() < levels.length ? levels[a.ordinal()] : 0;
	}

	static boolean learned(Art a) {
		return level(a) > 0;
	}

	/** Whether the passive of an art applies. */
	static boolean has(Art a) {
		return open ? art == a : learned(a);
	}

	/** Energy to start a technique. */
	static float cost(Spell s) {
		return s.startCost() * Progress.thrift(s, level(s.art));
	}

	/** Survival, and no art learned yet. */
	static boolean lost() {
		return !open && art == null && !learned(Art.INVERSION) && !learned(Art.BARRIERE);
	}

	static int cooldown(Spell s) {
		return s.ordinal() < cooldowns.length ? cooldowns[s.ordinal()] : 0;
	}

	static void flash(int color, int ticks) {
		flashColor = color;
		flashLeft = flashTotal = ticks;
	}

	static void domain(String id, int color) {
		title = id;
		titleColor = color;
		titleLeft = 60;
		flash(color, 12);
	}

	static void tick() {
		if (flashLeft > 0) flashLeft--;
		if (titleLeft > 0) titleLeft--;
		shown += (energy - shown) * 0.4F;
		chargeO = chargeShown;
		chargeShown = charge < 0 ? 0 : chargeShown + (charge - chargeShown) * 0.6F;
	}

	static void clear() {
		flashLeft = titleLeft = flags = 0;
		charge = -1;
		art = null;
		SIGNS.clear();
		open = true;
		magic = Magic.MAX;
		levels = new int[Art.ALL.length];
		cooldowns = new int[Spell.ALL.length];
	}

	static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (SceneScreen.on()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
		int w = g.guiWidth(), h = g.guiHeight();
		if (flashLeft > 0) g.fill(0, 0, w, h, Draw.alpha(flashColor, 0.65 * flashLeft / flashTotal));

		Font font = mc.font;
		if (magic > 0) panel(g, font, mc.player.isCreative(), w, h);

		SignWheel.draw(g, font, w, h);
		if (ZenkaiClient.drawing()) stroke(g, font, w, h);
		if (charge >= 0) {
			// two gauges, one after the other: power (breaks nothing), then destruction
			int gw = 70, gx = w / 2 - gw / 2, gy = h / 2 + 16;
			float c = net.minecraft.util.Mth.lerp(delta.getGameTimeDeltaPartialTick(false), chargeO, chargeShown);
			boolean max = charge >= 1, domain = ZenkaiClient.current().domain();
			int power = max ? 0xFFFFC91F : 0xFF7FB8FF;
			g.fill(gx - 1, gy - 1, gx + gw + 1, gy + 5, 0xC0000000);
			g.fillGradient(gx, gy, gx + (int) (gw * (max ? 1 : Math.clamp(c, 0F, 1F))), gy + 4, Draw.mix(power, -1, 0.4), power);
			if (max && domain) g.centeredText(font, Component.translatable("zenkai.power_max"), w / 2, gy + 8, 0xFFFFC91F);
			else if (max) {
				boolean ruin = charge > 1;
				g.fill(gx - 1, gy + 5, gx + gw + 1, gy + 11, 0xC0000000);
				if (ruin) g.fillGradient(gx, gy + 6, gx + (int) (gw * (charge >= 2 ? 1 : Math.clamp(c - 1, 0F, 1F))), gy + 10, 0xFFFF9A4A, 0xFFE01818);
				g.centeredText(font, Component.translatable(charge >= 2 ? "zenkai.ruin_max" : ruin ? "zenkai.ruin" : "zenkai.power_max"), w / 2, gy + 14, ruin ? 0xFFFF5030 : 0xFFFFC91F);
			}
		}

		if (titleLeft > 0) {
			double a = Math.min(1, Math.min(titleLeft / 12.0, (62 - titleLeft) / 6.0));
			int band = h / 4;
			g.fill(0, band - 8, w, band + 32, Draw.alpha(0, 0.6 * a));
			if (a > 0.05) {
				g.centeredText(font, Component.translatable("zenkai.domain"), w / 2, band - 2, Draw.alpha(0xFFFFFF, a));
				g.pose().pushMatrix();
				g.pose().translate(w / 2F, band + 11);
				g.pose().scale(2, 2);
				g.centeredText(font, Component.translatable("zenkai.domain." + title), 0, 0, Draw.alpha(Draw.mix(titleColor, -1, 0.3), a));
				g.pose().popMatrix();
			}
		}
	}

	/** The cut being drawn, as it will fly. */
	private static void stroke(GuiGraphicsExtractor g, Font font, int w, int h) {
		double[] s = Aim.stroke();
		if (s == null) {
			g.centeredText(font, Component.translatable("zenkai.draw"), w / 2, h / 2 + 42, 0xFFFFD0D0);
			return;
		}
		double dx = s[2] - s[0], dy = s[3] - s[1];
		int half = (int) (Math.hypot(dx, dy) / 2), t = 1 + Math.round(2 * Math.min(1, charge));
		g.pose().pushMatrix();
		g.pose().translate(w / 2F + (float) (s[0] + s[2]) / 2, h / 2F + (float) (s[1] + s[3]) / 2);
		g.pose().rotate((float) Math.atan2(dy, dx));
		// thinner and thinner towards both ends
		for (int i = 0; i < 4; i++) {
			int l = half * (4 + 2 * i) / 10;
			g.fill(-l, -(t + 3 - i), l, t + 3 - i, 0x38FF1828);
		}
		g.fill(-half * 9 / 10, -t / 2 - 1, half * 9 / 10, t / 2 + 1, 0xFFFFE8E8);
		g.fill(-half, 0, half, 1, 0xFFFFFFFF);
		g.pose().popMatrix();
	}

	/** The two techniques at hand, left of the chosen one. */
	private static void quick(GuiGraphicsExtractor g, Font font, boolean creative, int x, int y) {
		for (int i = 0; i < Quick.SLOTS.length; i++) {
			Spell s = Quick.SLOTS[i];
			int top = y + i * 12;
			if (s == null || !ZenkaiClient.spare(i)) continue;
			g.fill(x, top, x + 12, top + 10, 0xFF000000 | (knows(s) ? s.color : 0x303040));
			g.fill(x + 1, top + 1, x + 11, top + 9, 0xE0101018);
			g.blit(RenderPipelines.GUI_TEXTURED, icon(s), x + 2, top + 1, 0, 0, 8, 8, 32, 32, 32, 32, !knows(s) || energy < cost(s) && !creative ? 0xFF606060 : -1);
			int cd = cooldown(s);
			if (cd == 0) continue;
			g.fill(x + 1, top + 1, x + 11, top + 9, 0xA0000000);
			String left = cd >= 20 ? "" + (cd + 19) / 20 : "." + cd / 2;
			g.pose().pushMatrix();
			g.pose().translate(x + 6, top + 2.5F);
			g.pose().scale(0.7F, 0.7F);
			g.centeredText(font, left, 0, 0, -1);
			g.pose().popMatrix();
		}
	}

	/** Right of the hotbar; above it when the window is too narrow. */
	private static void panel(GuiGraphicsExtractor g, Font font, boolean creative, int w, int h) {
		Spell s = ZenkaiClient.current();
		int bw = 70, x = w - bw - 27, y = x > w / 2 + 94 ? h - 26 : h - 80, cd = cooldown(s);
		int bx = x + 24;
		boolean poor = energy < cost(s) && !creative;
		if (lost()) {
			// energy, and nothing to spend it on yet but the fists
			bar(g, bx, y, bw, -1, false);
			signs(g, font, x, y + 5);
			return;
		}
		g.fill(x - 1, y - 1, x + 21, y + 21, 0xFF000000 | s.color);
		g.fill(x, y, x + 20, y + 20, 0xE0101018);
		g.blit(RenderPipelines.GUI_TEXTURED, icon(s), x + 2, y + 2, 0, 0, 16, 16, 32, 32, 32, 32, poor ? 0xFF606060 : -1);
		if (cd > 0) {
			int c = Math.min(20, Math.max(1, Math.round(20 * cd / Math.max(1, s.cooldown * Progress.wait(level(s.art))))));
			g.fill(x, y + 20 - c, x + 20, y + 20, 0xA0000000);
			g.centeredText(font, cd >= 20 ? "" + (cd + 19) / 20 : "." + cd / 2, x + 10, y + 6, -1);
		}
		// a long name shrinks to the width of the bar
		String name = name(s).getString();
		float k = Math.clamp(bw / (float) font.width(name), 0.6F, 1F);
		g.pose().pushMatrix();
		g.pose().translate(bx, y + 9 * (1 - k));
		g.pose().scale(k, k);
		g.text(font, font.plainSubstrByWidth(name, (int) (bw / k) + 1), 0, 0, 0xFF000000 | Draw.mix(s.color, -1, 0.35));
		g.pose().popMatrix();
		bar(g, bx, y, bw, cost(s), poor);

		quick(g, font, creative, x - 14, y - 1);
		if (!open && learned(s.art) && s != Spell.SIGNS && !s.art.single()) {
			// mastery: level, and a thin line up to the next one
			Component l = Component.translatable("zenkai.level", level(s.art));
			g.fill(bx - 1, y + 18, bx + bw + 1, y + 21, 0xFF000000);
			g.fill(bx, y + 19, bx + bw * next[s.art.ordinal()] / 100, y + 20, s.art.color);
			g.text(font, l, bx + bw - font.width(l), y - 10, s.art.color);
		}

		signs(g, font, x, y);
	}

	/** cost = where the mark of the chosen technique goes, under 0 = none. */
	private static void bar(GuiGraphicsExtractor g, int bx, int y, int bw, float cost, boolean poor) {
		g.fill(bx - 1, y + 11, bx + bw + 1, y + 18, 0xFF000000);
		int fill = (int) (bw * Math.clamp(shown / max, 0F, 1F)), color = 0xFF4C7DFF;
		g.fill(bx, y + 12, bx + bw, y + 17, 0xFF1B1B2B);
		g.fillGradient(bx, y + 12, bx + fill, y + 17, Draw.mix(color, -1, 0.45), color);
		if (cost < 0) return;
		int need = Math.min(bw - 1, (int) (bw * cost / max));
		g.fill(bx + need, y + 12, bx + need + 1, y + 17, poor ? 0xFFFF4040 : 0xA0FFFFFF);
	}

	/** What lasts, above the bar. */
	private static void signs(GuiGraphicsExtractor g, Font font, int x, int y) {
		int fx = x;
		for (int i = 0; i < LASTING.length; i++) {
			Spell t = LASTING[i];
			if ((flags & LASTING_FLAGS[i]) == 0) continue;
			g.fill(fx, y - 15, fx + 12, y - 3, 0xC0101018);
			g.blit(RenderPipelines.GUI_TEXTURED, icon(t), fx + 1, y - 14, 0, 0, 10, 10, 32, 32, 32, 32, -1);
			fx += 14;
		}
		if ((flags & Engine.FLAG_FISTS) != 0) {
			g.fill(fx, y - 15, fx + 12, y - 3, 0xC0101018);
			g.blit(RenderPipelines.GUI_TEXTURED, FISTS, fx + 1, y - 14, 0, 0, 10, 10, 32, 32, 32, 32);
			fx += 14;
		}
		if ((flags & Engine.FLAG_GUARD) != 0) {
			g.fill(fx, y - 15, fx + 12, y - 3, 0xC0101018);
			g.blit(RenderPipelines.GUI_TEXTURED, GUARD, fx + 1, y - 14, 0, 0, 10, 10, 32, 32, 32, 32, -1);
			g.text(font, guard() + "%", fx + 14, y - 13, 0xFFBFE0FF);
		}
	}
}
