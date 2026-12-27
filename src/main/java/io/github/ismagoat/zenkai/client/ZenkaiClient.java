package io.github.ismagoat.zenkai.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.ismagoat.zenkai.Net;
import io.github.ismagoat.zenkai.ZenkaiMod;
import io.github.ismagoat.zenkai.Spell;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class ZenkaiClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(ZenkaiMod.id("controls"));
	static final KeyMapping CAST = key("cast", InputConstants.KEY_R);
	static final KeyMapping WHEEL = key("wheel", InputConstants.KEY_G);
	static final KeyMapping CHARGE = key("charge", InputConstants.KEY_H);

	static Spell selected = Spell.BLUE;
	private static Spell holding;
	private static boolean castDown, chargeDown;

	private static KeyMapping key(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.zenkai." + name, InputConstants.Type.KEYSYM, code, CATEGORY));
	}

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Net.State.TYPE, (p, ctx) -> {
			Hud.energy = p.energy();
			Hud.max = p.max();
			Hud.charge = p.charge();
			Hud.flags = p.flags();
			Hud.cooldowns = p.cooldowns();
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (p, ctx) -> ClientFx.start(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.FxStop.TYPE, (p, ctx) -> ClientFx.stop(p.id()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
			Hud.clear();
			holding = null;
			castDown = chargeDown = false;
		});
		ClientTickEvents.END_CLIENT_TICK.register(ZenkaiClient::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(FxRenderer::render);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ZenkaiMod.id("hud"), Hud::draw);
	}

	private static void tick(Minecraft mc) {
		ClientFx.tick(mc);
		Hud.tick();
		if (mc.player == null) return;
		if (WHEEL.consumeClick() && mc.screen == null) mc.setScreen(new WheelScreen());
		while (WHEEL.consumeClick()) { }

		// a tap shorter than a tick is only seen by consumeClick
		boolean tapped = false;
		while (CAST.consumeClick()) tapped = true;
		boolean cast = (CAST.isDown() || tapped && !castDown) && mc.screen == null;
		if (cast && !castDown) {
			send(selected.ordinal(), true);
			holding = selected.charge > 0 ? selected : null;
		} else if (!cast && castDown && holding != null) {
			send(holding.ordinal(), false);
			holding = null;
		}
		castDown = cast;

		boolean charge = CHARGE.isDown() && mc.screen == null;
		if (charge != chargeDown) send(-1, charge);
		chargeDown = charge;
	}

	private static void send(int spell, boolean press) {
		if (ClientPlayNetworking.canSend(Net.Cast.TYPE)) ClientPlayNetworking.send(new Net.Cast(spell, press));
	}

	/** For the player model mixin, which lives in another package. */
	public static io.github.ismagoat.zenkai.FxKind pose(int entity) {
		return ClientFx.pose(entity);
	}
}
