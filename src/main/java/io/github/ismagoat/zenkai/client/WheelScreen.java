package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Spell;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** Hold the key, point at a spell, let go. The wheel or the arrows change the school. */
final class WheelScreen extends Screen {
	private static final int RADIUS = 78;
	private Spell.School school = ZenkaiClient.selected.school;
	private Spell hover;

	WheelScreen() {
		super(Component.translatable("zenkai.wheel"));
	}

	private Spell[] spells() {
		return Arrays.stream(Spell.ALL).filter(s -> s.school == school).toArray(Spell[]::new);
	}

	private void turn(int by) {
		Spell.School[] all = Spell.School.values();
		school = all[Math.floorMod(school.ordinal() + by, all.length)];
		hover = null;
	}

	private int cy() {
		return height / 2 + 4;
	}

	private Spell at(double mx, double my) {
		double dx = mx - width / 2.0, dy = my - cy();
		if (dx * dx + dy * dy < 24 * 24) return null;
		Spell[] list = spells();
		double a = Math.atan2(dx, -dy) / (Math.PI * 2) * list.length;
		return list[Math.floorMod(Math.round((float) a), list.length)];
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
		g.fill(0, 0, width, height, 0x70000010);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		int cx = width / 2, cy = cy();
		hover = at(mx, my);
		Spell.School[] schools = Spell.School.values();
		for (int i = 0; i < schools.length; i++) {
			int x = cx + (i - 1) * 100, ty = 6;
			boolean on = schools[i] == school;
			g.fill(x - 47, ty, x + 47, ty + 15, on ? 0xE0303050 : 0x90101018);
			if (on) g.fill(x - 47, ty + 14, x + 47, ty + 15, 0xFF9FB8FF);
			g.centeredText(font, Component.translatable("zenkai.school." + schools[i].name().toLowerCase(java.util.Locale.ROOT)), x, ty + 4, on ? -1 : 0xFFA0A0A0);
		}
		Spell[] list = spells();
		for (int i = 0; i < list.length; i++) {
			Spell s = list[i];
			double a = Math.PI * 2 * i / list.length;
			int x = cx + (int) Math.round(Math.sin(a) * RADIUS), y = cy - (int) Math.round(Math.cos(a) * RADIUS), r = s == hover ? 17 : 14;
			boolean poor = Hud.energy < s.startCost() && !minecraft.player.isCreative();
			g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, s == hover || s == ZenkaiClient.selected ? 0xFF000000 | s.color : 0xFF303040);
			g.fill(x - r, y - r, x + r, y + r, 0xF0101018);
			int k = r - 3;
			g.blit(RenderPipelines.GUI_TEXTURED, Hud.icon(s), x - k, y - k, 0, 0, k * 2, k * 2, 32, 32, 32, 32, poor ? 0xFF606060 : -1);
			int cd = Hud.cooldown(s);
			if (cd > 0) {
				g.fill(x - r, y - r, x + r, y + r, 0x90000000);
				g.centeredText(font, "" + (cd + 19) / 20, x, y - 4, -1);
			}
		}
		Spell s = hover != null ? hover : ZenkaiClient.selected;
		g.fill(cx - 55, cy - 27, cx + 55, cy + 33, 0xB0080810);
		g.centeredText(font, Hud.name(s), cx, cy - 22, 0xFF000000 | Draw.mix(s.color, -1, 0.35));
		int y = cy - 10;
		for (var line : font.split(Component.translatable("zenkai.spell." + s.id + ".desc"), 104)) {
			g.centeredText(font, line, cx, y, 0xFFD0D0D0);
			y += 9;
		}
		g.centeredText(font, s.charge > 0 ? Component.translatable("zenkai.cost_range", Math.round(s.startCost()), s.cost) : Component.translatable("zenkai.cost", s.cost), cx, y + 1, 0xFF7FA8FF);
	}

	private void choose() {
		if (hover != null) ZenkaiClient.selected = hover;
		onClose();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		if (e.y() < 24) {
			int i = (int) Math.floor((e.x() - width / 2.0 + 150) / 100);
			if (i >= 0 && i < 3) school = Spell.School.values()[i];
			return true;
		}
		if (e.button() == 1) turn(1);
		else {
			hover = at(e.x(), e.y());
			choose();
		}
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		turn(dy > 0 ? -1 : 1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		if (e.key() == 263 || e.key() == 262) {
			turn(e.key() == 263 ? -1 : 1);
			return true;
		}
		return super.keyPressed(e);
	}

	@Override
	public boolean keyReleased(KeyEvent e) {
		if (!ZenkaiClient.WHEEL.matches(e)) return super.keyReleased(e);
		choose();
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
