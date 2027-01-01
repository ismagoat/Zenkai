package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Art;
import io.github.ismagoat.zenkai.Net;
import io.github.ismagoat.zenkai.ScrollItem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Talking to a keeper: what it says, what can be won, and above all what will be lost. */
final class MeetScreen extends Screen {
	private static final int W = 300, H = 196;
	private final Net.Meet meet;
	private final Art art;
	private Button yes;
	/** The hand of a player who clicks fast must not accept by accident. */
	private int age;

	MeetScreen(Net.Meet meet) {
		super(Component.translatable("zenkai.boss." + Art.ALL[meet.art()].id));
		this.meet = meet;
		this.art = Art.ALL[meet.art()];
	}

	private int left() { return (width - W) / 2; }
	private int top() { return Math.max(2, (height - H) / 2); }

	@Override
	protected void init() {
		int y = top() + H - 26;
		yes = addRenderableWidget(Button.builder(Component.translatable("zenkai.duel.accept"), b -> {
			if (ClientPlayNetworking.canSend(Net.Accept.TYPE)) ClientPlayNetworking.send(new Net.Accept(meet.entity()));
			onClose();
		}).bounds(left() + 8, y, 140, 20).build());
		yes.active = age > 20;
		addRenderableWidget(Button.builder(Component.translatable("zenkai.duel.refuse"), b -> onClose()).bounds(left() + W - 148, y, 140, 20).build());
	}

	@Override
	public void tick() {
		if (++age > 20) yes.active = true;
		var e = minecraft.level == null ? null : minecraft.level.getEntity(meet.entity());
		if (e == null || !e.isAlive() || e.distanceTo(minecraft.player) > 9) onClose();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
		g.fill(0, 0, width, height, 0x90000008);
		int x = left(), y = top();
		g.fill(x, y, x + W, y + H, 0xF0101018);
		g.fill(x, y, x + W, y + 2, art.color);
		g.fill(x + 8, y + 26, x + 84, y + 146, 0xFF07070C);
		g.fill(x + 8, y + 145, x + 84, y + 146, art.color);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
		super.extractRenderState(g, mx, my, pt);
		int x = left(), y = top(), soft = 0xFF000000 | Draw.mix(art.color, -1, 0.35);
		g.centeredText(font, title, width / 2, y + 9, soft);
		if (minecraft.level != null && minecraft.level.getEntity(meet.entity()) instanceof LivingEntity e)
			InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 9, y + 27, x + 83, y + 145, 50, 0.06F, mx, my, e);
		int tx = x + 92, w = W - 100, line = y + 28;
		for (var l : font.split(Component.translatable("zenkai.boss." + art.id + ".words").withStyle(net.minecraft.ChatFormatting.ITALIC), w)) { g.text(font, l, tx, line, 0xFFE0E0E8); line += 10; }
		line += 6;
		g.item(new ItemStack(ScrollItem.ALL.get(art)), tx, line - 1);
		for (var l : font.split(Component.translatable(meet.known() ? "zenkai.duel.prize_known" : "zenkai.duel.prize", Component.translatable("zenkai.art." + art.id).withColor(soft)), w - 20)) { g.text(font, l, tx + 20, line, 0xFFC0C0C8); line += 10; }
		line = Math.max(line + 5, y + 96);
		for (String k : new String[] {"zenkai.duel.warn1", "zenkai.duel.warn2"}) {
			for (var l : font.split(Component.translatable(k), w)) { g.text(font, l, tx, line, 0xFFFF6A5A); line += 10; }
			line += 2;
		}
		g.centeredText(font, Component.translatable("zenkai.duel.ask"), width / 2, y + H - 41, 0xFFFFFFFF);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
