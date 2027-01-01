package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Signs;
import io.github.ismagoat.zenkai.Spell;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

/** A page of a grimoire: one technique and its signs. */
final class PageScreen extends Screen {
	private static final int INK = 0xFF3A2414, W = 190, H = 124;
	private final Spell spell;

	PageScreen(Spell spell) {
		super(Hud.name(spell));
		this.spell = spell;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		int x = (width - W) / 2, y = (height - H) / 2, cx = width / 2;
		g.fill(x - 3, y - 3, x + W + 3, y + H + 3, 0xFF2A1608);
		g.fill(x - 2, y - 2, x + W + 2, y + H + 2, 0xFF000000 | Draw.mix(spell.art.color, 0xFF000000, 0.35));
		g.fillGradient(x, y, x + W, y + H, 0xFFF3E4C0, 0xFFDCC493);
		g.fill(x + 6, y + 6, x + W - 6, y + 7, 0x603A2414);
		g.fill(x + 6, y + H - 7, x + W - 6, y + H - 6, 0x603A2414);
		g.fill(cx - 12, y + 13, cx + 12, y + 37, 0xFF101018);
		g.blit(RenderPipelines.GUI_TEXTURED, Hud.icon(spell), cx - 10, y + 15, 0, 0, 20, 20, 32, 32, 32, 32, -1);
		Component name = Hud.name(spell), art = Component.translatable("zenkai.art." + spell.art.id), how = Component.translatable("zenkai.signs.how", ZenkaiClient.CAST.getTranslatedKeyMessage());
		g.text(font, name, cx - font.width(name) / 2, y + 42, INK, false);
		g.text(font, art, cx - font.width(art) / 2, y + 53, 0xFF000000 | Draw.mix(spell.art.color, INK, 0.55), false);
		SignWheel.arrows(g, cx, y + 77, Arrays.stream(Signs.of(spell)).boxed().toList(), 16, INK);
		int line = y + 97;
		for (var part : font.split(how, W - 20)) {
			g.text(font, part, cx - font.width(part) / 2, line, 0xC03A2414, false);
			line += 10;
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
		onClose();
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
