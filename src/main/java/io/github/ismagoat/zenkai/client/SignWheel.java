package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Fists;
import io.github.ismagoat.zenkai.Hit;
import io.github.ismagoat.zenkai.Signs;
import io.github.ismagoat.zenkai.Spell;
import io.github.ismagoat.zenkai.ZenkaiMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

/** The little wheel of the hand signs: while the key is held the mouse moves its cursor, and each side it reaches is one sign. */
final class SignWheel {
	private static final int RADIUS = 36;
	private static final Identifier WHEEL = ZenkaiMod.id("textures/gui/sign_wheel.png"), SIDE = ZenkaiMod.id("textures/gui/sign_side.png");
	static final Identifier ARROW = ZenkaiMod.id("textures/gui/sign_arrow.png");
	private static final List<Integer> PATH = new ArrayList<>();
	private static boolean on;
	private static double x, y;
	/** Ticks a mistake stays red, and a success shows. */
	private static int wrong, done;
	private static List<Integer> shown = List.of();
	private static Spell made;

	private SignWheel() {}

	static boolean on() {
		return on;
	}

	static void start() {
		on = true;
		PATH.clear();
		x = y = 0;
		wrong = done = 0;
	}

	static void stop() {
		if (!on) return;
		on = false;
		part();
	}

	private static void part() {
		ZenkaiClient.fist(Fists.SIGN, -1);
		Anims.part();
	}

	static void tick() {
		if (wrong > 0) wrong--;
		if (done > 0) done--;
	}

	/** Mouse movement, in screen pixels. */
	static void move(Minecraft mc, double dx, double dy) {
		var w = mc.getWindow();
		x += dx * w.getGuiScaledWidth() / w.getScreenWidth();
		y += dy * w.getGuiScaledHeight() / w.getScreenHeight();
		double d = Math.hypot(x, y);
		if (d > RADIUS) { x *= RADIUS / d; y *= RADIUS / d; }
		if (d < RADIUS * 0.7 || wrong > 5) return;
		// a side is reached near its middle: the corners between two sides belong to nobody
		if (Math.min(Math.abs(x), Math.abs(y)) > 0.62 * Math.max(Math.abs(x), Math.abs(y))) return;
		int side = Math.abs(x) > Math.abs(y) ? x > 0 ? Signs.RIGHT : Signs.LEFT : y > 0 ? Signs.DOWN : Signs.UP;
		if (!PATH.isEmpty() && PATH.getLast() == side) return;
		reach(mc, side);
	}

	private static void reach(Minecraft mc, int side) {
		PATH.add(side);
		shown = List.copyOf(PATH);
		ZenkaiClient.fist(Fists.SIGN, side);
		Anims.guess(mc, Hit.sign(side), Hit.SIGN_UP.ticks);
		List<Spell> can = Signs.after(PATH);
		if (can.isEmpty()) {
			wrong = 10;
			PATH.clear();
			x = y = 0;
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.FIRE_EXTINGUISH, 1.6F, 0.5F));
			return;
		}
		if (can.size() > 1 || Signs.of(can.getFirst()).length > PATH.size()) return;
		made = can.getFirst();
		done = 24;
		on = false;
		part();
		mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 1.5F, 0.7F));
		ZenkaiClient.signed(mc, made);
	}

	/** One side as an arrow of 8 pixels, its middle at a place. */
	static void arrow(GuiGraphicsExtractor g, float x, float y, int side, float size, int color) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().rotate((float) (Math.PI / 2 * side));
		g.pose().scale(size / 16, size / 16);
		g.blit(RenderPipelines.GUI_TEXTURED, ARROW, -8, -8, 0, 0, 16, 16, 32, 32, 32, 32, color);
		g.pose().popMatrix();
	}

	static void arrows(GuiGraphicsExtractor g, int cx, int y, List<Integer> sides, float size, int color) {
		for (int i = 0; i < sides.size(); i++) arrow(g, cx + (i - (sides.size() - 1) / 2F) * (size + 1), y, sides.get(i), size, color);
	}

	static void draw(GuiGraphicsExtractor g, Font font, int w, int h) {
		int cx = w / 2, cy = h / 2;
		if (!on) {
			if (done > 0) {
				g.centeredText(font, Hud.name(made), cx, cy + 26, 0xFF000000 | Draw.mix(made.color, -1, 0.35));
				arrows(g, cx, cy + 42, shown, 9, 0xFF000000 | made.color);
			}
			return;
		}
		int r = RADIUS + 8;
		g.blit(RenderPipelines.GUI_TEXTURED, WHEEL, cx - r, cy - r, 0, 0, r * 2, r * 2, 128, 128, 128, 128, wrong > 0 ? 0xFFFF6060 : -1);
		if (!PATH.isEmpty()) {
			g.pose().pushMatrix();
			g.pose().translate(cx, cy);
			g.pose().rotate((float) (Math.PI / 2 * PATH.getLast()));
			g.blit(RenderPipelines.GUI_TEXTURED, SIDE, -r, -r, 0, 0, r * 2, r * 2, 128, 128, 128, 128, -1);
			g.pose().popMatrix();
		}
		int px = cx + (int) Math.round(x), py = cy + (int) Math.round(y);
		g.fill(px - 2, py - 2, px + 3, py + 3, 0xFF000000);
		g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFFFFFF);
		if (wrong > 0) arrows(g, cx, cy + r + 8, shown, 9, 0xFFFF4040);
		else arrows(g, cx, cy + r + 8, PATH, 9, 0xFFCFE6FF);
	}
}
