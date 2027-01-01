package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Art;
import io.github.ismagoat.zenkai.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** One scroll too many: for each choice, what is kept and what is forgotten. Closing it keeps the scroll. */
final class ChooseScreen extends Screen {
	private static final int W = 270, H = 30, STEP = 34;
	private final Net.Choose ask;
	/** All that is known: each art is given up in at least one of the ways. */
	private final int known;

	ChooseScreen(Net.Choose ask) {
		super(Component.translatable("zenkai.choose", name(Art.ALL[ask.art()], false)));
		this.ask = ask;
		int all = 0;
		for (int way : ask.ways()) all |= way;
		known = all;
	}

	private static MutableComponent name(Art a, boolean lost) {
		MutableComponent n = Component.translatable("zenkai.art." + a.id);
		return lost ? n.withColor(0xFFC0C0) : n.withColor(0xFFFFFF & Draw.mix(a.color, -1, 0.35));
	}

	private static Component list(int set, boolean lost) {
		MutableComponent list = Component.empty();
		for (Art a : Art.ALL) if ((set >> a.ordinal() & 1) != 0) {
			if (!list.getSiblings().isEmpty()) list.append(", ");
			list.append(name(a, lost));
		}
		if (set == 0) list.append(Component.translatable("zenkai.nothing"));
		return Component.translatable(lost ? "zenkai.forget" : "zenkai.keep", list).withStyle(lost ? ChatFormatting.RED : ChatFormatting.GREEN);
	}

	private int top() {
		return Math.max(24, height / 2 - ask.ways().length * STEP / 2 - 12);
	}

	@Override
	protected void init() {
		int y = top();
		for (int way : ask.ways()) {
			addRenderableWidget(Button.builder(Component.empty(), b -> {
				if (ClientPlayNetworking.canSend(Net.Forget.TYPE)) ClientPlayNetworking.send(new Net.Forget(ask.art(), way));
				onClose();
			}).bounds((width - W) / 2, y, W, H).createNarration(d -> Component.empty().append(list(known & ~way, false)).append(". ").append(list(way, true))).build());
			y += STEP;
		}
		addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose()).bounds((width - W) / 2, y + 4, W, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		int y = top();
		g.centeredText(font, title, width / 2, y - 16, -1);
		for (int way : ask.ways()) {
			g.centeredText(font, list(known & ~way, false), width / 2, y + 5, -1);
			g.centeredText(font, list(way, true), width / 2, y + 17, -1);
			y += STEP;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
