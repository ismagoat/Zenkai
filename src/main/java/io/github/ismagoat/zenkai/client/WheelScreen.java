package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Art;
import io.github.ismagoat.zenkai.Progress;
import io.github.ismagoat.zenkai.ScrollItem;
import io.github.ismagoat.zenkai.Signs;
import io.github.ismagoat.zenkai.Spell;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * Hold the key, point at a technique, let go. The mouse wheel or the arrows change the art, among those learned.
 * Pressing a quick key instead puts the technique on that key. What is not known yet is only a question mark.
 */
final class WheelScreen extends Screen {
	private static final int RADIUS = 78, TAB = 20;
	private Art art = shown(ZenkaiClient.selected.art) ? ZenkaiClient.selected.art : known().length > 0 ? known()[0] : ZenkaiClient.selected.art;
	private Spell hover;
	private final long opened = System.currentTimeMillis();

	WheelScreen() {
		super(Component.translatable("zenkai.wheel"));
	}

	/** Element whose signs are listed. */
	private Art element;

	private Spell[] spells() {
		if (art == Art.AVATAR) return new Spell[] {Spell.SIGNS};
		return Arrays.stream(Spell.ALL).filter(s -> s.art == art && s != Spell.BLACK_FLASH).toArray(Spell[]::new);
	}

	private void turn(int by) {
		if (Hud.lost()) return;
		for (int i = 0; i < Art.ALL.length; i++) {
			art = Art.ALL[Math.floorMod(art.ordinal() + by, Art.ALL.length)];
			if (shown(art)) break;
		}
		hover = null;
	}

	/** Only the arts that are learned are shown. */
	private static Art[] known() {
		return Arrays.stream(Art.ALL).filter(WheelScreen::shown).toArray(Art[]::new);
	}

	/** The elements share one place, that of their union: their techniques are not chosen but signed. */
	private static boolean shown(Art a) {
		return a == Art.AVATAR ? Hud.elements() : a.kind != Art.Kind.ELEMENT && Hud.learned(a);
	}

	/** Left side of the scroll number i in the row at the top. */
	private int tab(int i) {
		return width / 2 - known().length * TAB / 2 + i * TAB;
	}

	private int cy() {
		return height / 2 + 14;
	}

	private Spell at(double mx, double my) {
		double dx = mx - width / 2.0, dy = my - cy();
		if (Hud.lost()) return null;
		if (art == Art.AVATAR) return Spell.SIGNS;
		if (dx * dx + dy * dy < 24 * 24) return null;
		Spell[] list = spells();
		double a = Math.atan2(dx, -dy) / (Math.PI * 2) * list.length;
		return list[Math.floorMod(Math.round((float) a), list.length)];
	}

	static Component text(Art a, String part) {
		return Component.translatable("zenkai.art." + a.id + part);
	}

	private static int soft(int color) {
		return 0xFF000000 | Draw.mix(color, -1, 0.35);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
		g.fill(0, 0, width, height, 0x70000010);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		int cx = width / 2, cy = cy();
		if (Hud.lost()) {
			if (Hud.magic > 0) general(g, cx, cy - 12);
			g.centeredText(font, Component.translatable(Hud.magic > 0 ? "zenkai.no_art" : "zenkai.closed"), cx, cy + 12, 0xFFC8C8D0);
			return;
		}
		hover = at(mx, my);
		Art[] arts = known();
		for (int i = 0; i < arts.length; i++) {
			Art a = arts[i];
			int x = tab(i);
			g.fill(x, 2, x + TAB - 2, 20, a == art ? 0xF0383860 : 0x90101018);
			if (a == art) g.fill(x, 19, x + TAB - 2, 21, a.color);
			// the union of the elements has no scroll
			if (ScrollItem.ALL.containsKey(a)) g.item(new ItemStack(ScrollItem.ALL.get(a)), x + 1, 3);
			else g.blit(RenderPipelines.GUI_TEXTURED, Hud.icon(a == Art.AVATAR ? Spell.SIGNS : a == Art.INVERSION ? Spell.HEAL : Spell.BARRIER), x + 1, 3, 0, 0, 16, 16, 32, 32, 32, 32, -1);
		}
		if (art == Art.AVATAR) { elements(g, cx, mx, my); return; }
		if (Hud.open || art.single()) {
			g.centeredText(font, text(art, ""), cx, 24, soft(art.color));
			if (!Hud.open) general(g, 60, height - 26);
		} else {
			g.centeredText(font, Component.translatable("zenkai.mastery", text(art, ""), Hud.level(art)), cx, 23, soft(art.color));
			line(g, cx, 32, Hud.next[art.ordinal()], art.color);
			general(g, 60, height - 26);
		}

		Spell[] list = spells();
		for (int i = 0; i < list.length; i++) {
			Spell s = list[i];
			boolean known = Hud.knows(s);
			double a = Math.PI * 2 * i / list.length;
			int x = cx + (int) Math.round(Math.sin(a) * RADIUS), y = cy - (int) Math.round(Math.cos(a) * RADIUS), r = s == hover ? 17 : 14;
			boolean poor = Hud.energy < Hud.cost(s) && !minecraft.player.isCreative();
			g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, known && (s == hover || s == ZenkaiClient.selected) ? 0xFF000000 | s.color : 0xFF303040);
			g.fill(x - r, y - r, x + r, y + r, 0xF0101018);
			int k = r - 3;
			g.blit(RenderPipelines.GUI_TEXTURED, Hud.icon(s), x - k, y - k, 0, 0, k * 2, k * 2, 32, 32, 32, 32, !known ? 0xFF303038 : poor ? 0xFF606060 : -1);
			for (int k1 = 0; k1 < Quick.SLOTS.length; k1++) if (Quick.SLOTS[k1] == s && ZenkaiClient.spare(k1)) {
				g.fill(x + r - 7, y - r - 1, x + r + 1, y - r + 9, 0xFFFFD36A);
				g.text(font, "" + (k1 + 1), x + r - 5, y - r, 0xFF101018, false);
			}
			int cd = Hud.cooldown(s);
			if (!known) {
				g.fill(x - r, y - r, x + r, y + r, 0xC0101018);
				g.centeredText(font, "???", x, y - 4, 0xFF9090A0);
			}
			else if (cd > 0) {
				g.fill(x - r, y - r, x + r, y + r, 0x90000000);
				g.centeredText(font, "" + (cd + 19) / 20, x, y - 4, -1);
			}
		}
		Spell s = hover != null ? hover : ZenkaiClient.selected;
		if (Hud.learned(art)) {
			Component hint = ZenkaiClient.spare(0) && ZenkaiClient.spare(1)
				? Component.translatable("zenkai.quick", ZenkaiClient.QUICK[0].getTranslatedKeyMessage(), ZenkaiClient.QUICK[1].getTranslatedKeyMessage())
				: Component.translatable("zenkai.quick.taken");
			int half = font.width(hint) / 2 + 4;
			g.fill(cx - half, height - 13, cx + half, height - 1, 0xE0080810);
			g.centeredText(font, hint, cx, height - 11, 0xFFC8C8D0);
		}
		if (s.art != art) return;
		if (!Hud.knows(s)) g.centeredText(font, "???", cx, cy - 4, 0xFF9090A0);
		else if (s.blood() > 0) g.centeredText(font, Component.translatable("zenkai.cost_life", new java.text.DecimalFormat("0.#").format(s.blood() / 2)), cx, cy + 2, 0xFFFF7080);
		else if (s == Spell.CHEAT) g.centeredText(font, Component.translatable("zenkai.cost_all"), cx, cy + 2, 0xFF7FA8FF);
		else g.centeredText(font, s.charge > 0 ? Component.translatable("zenkai.cost_range", Math.round(Hud.cost(s)), cost(s)) : Component.translatable("zenkai.cost", cost(s)), cx, cy + 2, 0xFF7FA8FF);
		if (Hud.knows(s)) g.centeredText(font, Hud.name(s), cx, cy - 10, soft(s.color));
	}

	/** One choice, the signs; below, the elements with their mastery, and the signs that are known. */
	private void elements(GuiGraphicsExtractor g, int cx, int mx, int my) {
		g.centeredText(font, Component.translatable("zenkai.elements"), cx, 24, soft(Art.AVATAR.color));
		if (!Hud.open) general(g, 60, height - 26);
		int y = 52;
		g.fill(cx - 15, y - 15, cx + 15, y + 15, 0xFF000000 | Spell.SIGNS.color);
		g.fill(cx - 14, y - 14, cx + 14, y + 14, 0xF0101018);
		g.blit(RenderPipelines.GUI_TEXTURED, Hud.icon(Spell.SIGNS), cx - 11, y - 11, 0, 0, 22, 22, 32, 32, 32, 32, -1);
		for (int i = 0; i < Quick.SLOTS.length; i++) if (Quick.SLOTS[i] == Spell.SIGNS && ZenkaiClient.spare(i)) {
			g.fill(cx + 7, y - 15 + i * 11, cx + 15, y - 5 + i * 11, 0xFFFFD36A);
			g.text(font, "" + (i + 1), cx + 9, y - 14 + i * 11, 0xFF101018, false);
		}
		g.centeredText(font, Hud.name(Spell.SIGNS), cx, y + 18, 0xFFCFE6FF);
		List<Art> have = new ArrayList<>();
		for (Art a : Art.ALL) if ((a.kind == Art.Kind.ELEMENT || a == Art.AVATAR) && Hud.learned(a)) have.add(a);
		if (element == null || !have.contains(element)) element = Hud.art != null && have.contains(Hud.art) ? Hud.art : have.getFirst();
		int row = y + 34;
		for (int i = 0; i < have.size(); i++) {
			Art a = have.get(i);
			int x = cx - have.size() * 15 + i * 30;
			if (mx >= x && mx < x + 28 && my >= row - 4 && my < row + 34) element = a;
			g.fill(x + 3, row, x + 25, row + 22, a == element ? 0xFF000000 | a.color : 0xFF303040);
			g.fill(x + 4, row + 1, x + 24, row + 21, 0xF0101018);
			if (ScrollItem.ALL.containsKey(a)) g.item(new ItemStack(ScrollItem.ALL.get(a)), x + 6, row + 3);
			else g.blit(RenderPipelines.GUI_TEXTURED, Hud.icon(Spell.MAGIC), x + 6, row + 3, 0, 0, 16, 16, 32, 32, 32, 32, -1);
			g.centeredText(font, "" + Hud.level(a), x + 14, row + 24, soft(a.color));
		}
		int line = row + 40;
		for (Spell s : Spell.ALL) {
			int[] sides = Signs.of(s);
			if (s.art != element || sides == null) continue;
			boolean ready = Hud.knows(s), read = Hud.signs(s);
			g.fill(cx - 104, line - 1, cx + 104, line + 11, 0xA0101018);
			g.blit(RenderPipelines.GUI_TEXTURED, Hud.icon(s), cx - 102, line, 0, 0, 10, 10, 32, 32, 32, 32, ready ? -1 : 0xFF404048);
			g.text(font, ready || read ? Hud.name(s) : Component.literal("???"), cx - 88, line + 1, ready ? soft(s.color) : 0xFF80808C, false);
			if (!read) g.text(font, "?", cx + 60, line + 1, 0xFF80808C, false);
			else for (int i = 0; i < sides.length; i++) SignWheel.arrow(g, cx + 100 - (sides.length - 1 - i) * 9.5F - 4, line + 5, sides[i], 9, ready ? 0xFFCFE6FF : 0xFF80808C);
			line += 13;
		}
	}

	private static int cost(Spell s) {
		return Math.round(s.cost * Progress.thrift(s, Hud.level(s.art)));
	}

	/** The general level, only shown here. */
	private void general(GuiGraphicsExtractor g, int x, int y) {
		g.centeredText(font, Component.translatable("zenkai.magic", Hud.magic), x, y, 0xFF9FD0FF);
		line(g, x, y + 10, Hud.magicNext, 0xFF6FB6FF);
	}

	private static void line(GuiGraphicsExtractor g, int cx, int y, int percent, int color) {
		int half = 50;
		g.fill(cx - half - 1, y, cx + half + 1, y + 3, 0xFF000000);
		g.fill(cx - half, y + 1, cx + half, y + 2, 0xFF1B1B2B);
		g.fill(cx - half, y + 1, cx - half + 2 * half * percent / 100, y + 2, color);
	}

	/** A quick key over a technique: it goes on that key. */
	private boolean assign(int slot) {
		if (hover == null || !Hud.knows(hover)) return true;
		Quick.set(slot, hover);
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F));
		return true;
	}

	private void choose() {
		if (hover != null && Hud.knows(hover)) ZenkaiClient.selected = hover;
		onClose();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		for (int i = 0; i < ZenkaiClient.QUICK.length; i++) if (ZenkaiClient.spare(i) && ZenkaiClient.QUICK[i].matchesMouse(e)) {
			hover = at(e.x(), e.y());
			return assign(i);
		}
		if (!Hud.lost() && e.y() < 24) {
			int i = (int) Math.floor((e.x() - tab(0)) / TAB);
			if (i >= 0 && i < known().length) art = known()[i];
			return true;
		}
		if (e.button() == 1) turn(1);
		else {
			hover = at(e.x(), e.y());
			choose();
		}
		return true;
	}

	/** The wheel on a mouse button: held, letting go chooses; a short press leaves it open for a click. */
	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (!ZenkaiClient.WHEEL.matchesMouse(e) || System.currentTimeMillis() - opened < 250) return super.mouseReleased(e);
		hover = at(e.x(), e.y());
		choose();
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double dx, double dy) {
		turn(dy > 0 ? -1 : 1);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent e) {
		for (int i = 0; i < ZenkaiClient.QUICK.length; i++) if (ZenkaiClient.spare(i) && ZenkaiClient.QUICK[i].matches(e)) return assign(i);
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
