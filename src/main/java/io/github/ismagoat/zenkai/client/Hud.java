package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Engine;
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
	static int[] cooldowns = new int[Spell.ALL.length];
	private static int flashColor, flashLeft, flashTotal = 1, titleLeft, titleColor;
	private static String title;

	private Hud() {}

	static Identifier icon(Spell s) {
		return ZenkaiMod.id("textures/spell/" + s.id + ".png");
	}

	static Component name(Spell s) {
		return Component.translatable("zenkai.spell." + s.id);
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
		cooldowns = new int[Spell.ALL.length];
	}

	static void draw(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
		int w = g.guiWidth(), h = g.guiHeight();
		if (flashLeft > 0) g.fill(0, 0, w, h, Draw.alpha(flashColor, 0.65 * flashLeft / flashTotal));

		Font font = mc.font;
		Spell s = ZenkaiClient.selected;
		int x = 6, y = h - 26, cd = cooldown(s);
		boolean poor = energy < s.startCost() && !mc.player.isCreative();
		g.fill(x - 1, y - 1, x + 21, y + 21, 0xFF000000 | s.color);
		g.fill(x, y, x + 20, y + 20, 0xE0101018);
		g.blit(RenderPipelines.GUI_TEXTURED, icon(s), x + 2, y + 2, 0, 0, 16, 16, 32, 32, 32, 32, poor ? 0xFF606060 : -1);
		if (cd > 0) {
			int c = Math.min(20, Math.max(1, 20 * cd / Math.max(1, s.cooldown)));
			g.fill(x, y + 20 - c, x + 20, y + 20, 0xA0000000);
			g.centeredText(font, cd >= 20 ? "" + (cd + 19) / 20 : "." + cd / 2, x + 10, y + 6, -1);
		}
		int bx = x + 25, bw = 72;
		g.text(font, font.plainSubstrByWidth(name(s).getString(), 100), bx, y, 0xFF000000 | Draw.mix(s.color, -1, 0.35));
		g.fill(bx - 1, y + 11, bx + bw + 1, y + 18, 0xFF000000);
		int fill = (int) (bw * Math.clamp(shown / max, 0F, 1F)), color = (flags & Engine.FLAG_SAIYAN) != 0 ? 0xFFFFC91F : 0xFF4C7DFF;
		g.fill(bx, y + 12, bx + bw, y + 17, 0xFF1B1B2B);
		g.fillGradient(bx, y + 12, bx + fill, y + 17, Draw.mix(color, -1, 0.45), color);
		int need = Math.min(bw - 1, (int) (bw * s.startCost() / max));
		g.fill(bx + need, y + 12, bx + need + 1, y + 17, poor ? 0xFFFF4040 : 0xA0FFFFFF);

		int fx = x;
		for (Spell t : new Spell[] {Spell.INFINITY, Spell.SUPER_SAIYAN, Spell.BLACK_FLASH}) {
			int flag = t == Spell.INFINITY ? Engine.FLAG_INFINITY : t == Spell.SUPER_SAIYAN ? Engine.FLAG_SAIYAN : Engine.FLAG_BLACK_FLASH;
			if ((flags & flag) == 0) continue;
			g.fill(fx, y - 15, fx + 12, y - 3, 0xC0101018);
			g.blit(RenderPipelines.GUI_TEXTURED, icon(t), fx + 1, y - 14, 0, 0, 10, 10, 32, 32, 32, 32, -1);
			fx += 14;
		}

		if (charge >= 0) {
			// two gauges, one after the other: power (breaks nothing), then destruction
			int gw = 70, gx = w / 2 - gw / 2, gy = h / 2 + 16;
			float c = net.minecraft.util.Mth.lerp(delta.getGameTimeDeltaPartialTick(false), chargeO, chargeShown);
			boolean max = charge >= 1;
			int power = max ? 0xFFFFC91F : 0xFF7FB8FF;
			g.fill(gx - 1, gy - 1, gx + gw + 1, gy + 5, 0xC0000000);
			g.fillGradient(gx, gy, gx + (int) (gw * (max ? 1 : Math.clamp(c, 0F, 1F))), gy + 4, Draw.mix(power, -1, 0.4), power);
			if (max) {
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
}
