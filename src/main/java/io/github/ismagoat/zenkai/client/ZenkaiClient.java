package io.github.ismagoat.zenkai.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.ismagoat.zenkai.Art;
import io.github.ismagoat.zenkai.Boss;
import io.github.ismagoat.zenkai.Engine;
import io.github.ismagoat.zenkai.Fists;
import io.github.ismagoat.zenkai.Hit;
import io.github.ismagoat.zenkai.FxKind;
import io.github.ismagoat.zenkai.Magic;
import io.github.ismagoat.zenkai.Net;
import io.github.ismagoat.zenkai.Spell;
import io.github.ismagoat.zenkai.ZenkaiMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ZenkaiClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(ZenkaiMod.id("controls"));
	static final KeyMapping CAST = key("cast", InputConstants.KEY_R);
	static final KeyMapping WHEEL = key("wheel", InputConstants.KEY_G);
	static final KeyMapping CHARGE = key("charge", InputConstants.KEY_H);
	static final KeyMapping FISTS = key("fists", InputConstants.KEY_V);
	/** The two side buttons of a mouse, unless changed in the controls. */
	static final KeyMapping[] QUICK = {side("quick1", 3), side("quick2", 4)};
	/** What casts: the main key, then the quick ones. */
	private static final KeyMapping[] CASTERS = {CAST, QUICK[0], QUICK[1]};

	/** Colour of a summoned mob, for the renderer mixin; absent = its own. */
	public static final RenderStateDataKey<Integer> TINT = RenderStateDataKey.create(() -> "zenkai:tint");

	/** Gesture of close combat, and what the arms hold otherwise. */
	public static final RenderStateDataKey<Anims.Pose> GESTURE = RenderStateDataKey.create(() -> "zenkai:gesture");
	public static final RenderStateDataKey<FxKind> HOLD = RenderStateDataKey.create(() -> "zenkai:hold");

	/** Reach of the fists, and ticks between two of the three taps of a roll. */
	private static final double REACH = 3.6;
	private static final int TAP = 7;
	private static final boolean[] moving = new boolean[4];
	private static int tapped = -1, taps, tapAge;
	private static boolean bracing;

	static Spell selected = Spell.BLUE;
	private static Spell holding;
	/** Which key holds it. */
	private static int holder;
	private static final boolean[] down = new boolean[CASTERS.length];
	private static boolean chargeDown;
	/** Ticks since a cast key was last down. */
	private static int idle = 1000;

	private static KeyMapping key(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.zenkai." + name, InputConstants.Type.KEYSYM, code, CATEGORY));
	}

	private static KeyMapping side(String name, int button) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.zenkai." + name, InputConstants.Type.MOUSE, button, CATEGORY));
	}

	@Override
	public void onInitializeClient() {
		Quick.load();
		ClientPlayNetworking.registerGlobalReceiver(Net.State.TYPE, (p, ctx) -> {
			Hud.energy = p.energy();
			Hud.max = p.max();
			Hud.charge = p.charge();
			Hud.flags = p.flags();
			Hud.cooldowns = p.cooldowns();
			Hud.art = p.art() < 0 ? null : Art.ALL[p.art()];
			Hud.levels = p.levels();
			Hud.next = p.next();
			Hud.open = p.open();
			Hud.magic = p.magic();
			Hud.magicNext = p.magicNext();
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.Fx.TYPE, (p, ctx) -> ClientFx.start(p));
		ClientPlayNetworking.registerGlobalReceiver(Net.Meet.TYPE, (p, ctx) -> { if (p.art() >= 0 && p.art() < Art.ALL.length) ctx.client().setScreen(new MeetScreen(p)); });
		ClientPlayNetworking.registerGlobalReceiver(Net.Scene.TYPE, (p, ctx) -> ctx.client().setScreen(new SceneScreen(p)));
		ClientPlayNetworking.registerGlobalReceiver(Net.Choose.TYPE, (p, ctx) -> { if (p.art() >= 0 && p.art() < Art.ALL.length) ctx.client().setScreen(new ChooseScreen(p)); });
		ClientPlayNetworking.registerGlobalReceiver(Net.Known.TYPE, (p, ctx) -> {
			Hud.SIGNS.clear();
			for (int i : p.spells()) if (i >= 0 && i < Spell.ALL.length) Hud.SIGNS.add(Spell.ALL[i]);
		});
		ClientPlayNetworking.registerGlobalReceiver(Net.Page.TYPE, (p, ctx) -> { if (p.spell() >= 0 && p.spell() < Spell.ALL.length && io.github.ismagoat.zenkai.Signs.of(Spell.ALL[p.spell()]) != null) ctx.client().setScreen(new PageScreen(Spell.ALL[p.spell()])); });
		ClientPlayNetworking.registerGlobalReceiver(Net.Anim.TYPE, (p, ctx) -> Anims.start(p));
		// the arms are up: they do not open doors
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> level.isClientSide() && fists() && wantsGuard(Minecraft.getInstance()) ? InteractionResult.FAIL : InteractionResult.PASS);
		EntityRendererRegistry.register(Boss.TYPE, BossRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(Net.FxStop.TYPE, (p, ctx) -> ClientFx.stop(p.id()));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
			Hud.clear();
			holding = null;
			SignWheel.stop();
			java.util.Arrays.fill(down, false);
			chargeDown = bracing = false;
			Anims.clear();
		});
		ClientTickEvents.END_CLIENT_TICK.register(ZenkaiClient::tick);
		// a click while drawing starts the stroke again from there, and hits nothing
		ClientPreAttackCallback.EVENT.register((mc, player, clicks) -> {
			if (SignWheel.on()) return true;
			if (!drawing()) return punch(mc, clicks);
			if (clicks > 0) Aim.restart(false);
			return true;
		});
		LevelRenderEvents.COLLECT_SUBMITS.register(FxRenderer::render);
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, old -> (g, dt) -> { if (!SceneScreen.on()) old.extractRenderState(g, dt); });
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, ZenkaiMod.id("hud"), Hud::draw);
	}

	private static void tick(Minecraft mc) {
		ClientFx.tick(mc);
		Hud.tick();
		Anims.tick(mc);
		SignWheel.tick();
		if (mc.player == null) return;
		// first art learned: point at its first technique
		if (!(selected == Spell.SIGNS ? Hud.elements() : Hud.learned(selected.art)) && Hud.art != null)
			for (Spell s : Spell.ALL) if (s.art == Hud.art) { selected = signs(s); break; }
		if (WHEEL.consumeClick() && mc.screen == null) mc.setScreen(new WheelScreen());
		while (WHEEL.consumeClick()) { }

		boolean cast = false;
		for (int i = 0; i < CASTERS.length; i++) cast |= caster(mc, i);

		// from the key press to the end of what it started, the body faces the crosshair
		idle = cast ? 0 : idle + 1;
		if (idle < 16 || ClientFx.steered(mc.player.getId())) Aim.follow(mc);

		boolean charge = CHARGE.isDown() && mc.screen == null;
		if (charge != chargeDown) send(-1, charge);
		chargeDown = charge;

		while (FISTS.consumeClick()) if (mc.screen == null) fist(Fists.TOGGLE, 0);
		boolean brace = wantsGuard(mc);
		if (brace != bracing) fist(Fists.GUARD, brace ? 1 : 0);
		bracing = brace;
		roll(mc);
	}

	static void fist(int action, int arg) {
		if (ClientPlayNetworking.canSend(Net.Fist.TYPE)) ClientPlayNetworking.send(new Net.Fist(action, arg));
	}

	static boolean fists() {
		return (Hud.flags & Engine.FLAG_FISTS) != 0;
	}

	private static boolean wantsGuard(Minecraft mc) {
		return Hud.magic >= Magic.GUARD && mc.screen == null && mc.options.keyUse.isDown() && mc.player.isShiftKeyDown()
			&& mc.player.getMainHandItem().isEmpty() && mc.player.getOffhandItem().isEmpty();
	}

	/** Charged fists take the clicks, unless a block is aimed at and nobody is in the way. */
	private static boolean punch(Minecraft mc, int clicks) {
		if (!fists() || !mc.player.getMainHandItem().isEmpty()) return false;
		if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK && !someone(mc)) return false;
		if (clicks > 0) {
			Aim.follow(mc);
			idle = 0;
			fist(Fists.PUNCH, 0);
			Anims.click(mc);
		}
		return true;
	}

	private static boolean someone(Minecraft mc) {
		Vec3 eye = mc.player.getEyePosition(), look = Aim.sight(mc);
		for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(REACH), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
			if (to.length() < REACH + 1 && to.normalize().dot(look) > 0.6) return true;
		}
		return false;
	}

	/** Three quick taps in the same direction while sneaking. */
	private static void roll(Minecraft mc) {
		KeyMapping[] keys = {mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight};
		if (++tapAge > TAP) taps = 0;
		for (int i = 0; i < 4; i++) {
			boolean now = keys[i].isDown();
			if (now && !moving[i] && mc.screen == null && mc.player.isShiftKeyDown()) {
				taps = tapped == i && taps > 0 ? taps + 1 : 1;
				tapped = i;
				tapAge = 0;
				if (taps == 3) {
					taps = 0;
					if (Hud.magic >= Magic.ROLL && !mc.player.isPassenger()) {
						// left and right are those of the screen
						Aim.follow(mc);
						idle = 0;
						fist(Fists.ROLL, i);
						Hit h = Hit.ALL[Hit.ROLL_FRONT.ordinal() + i];
						Anims.guess(mc, h, mc.player.onGround() ? h.ticks : Fists.FLIP);
					}
				}
			}
			moving[i] = now;
		}
	}

	/** Whether a quick key is its own: one that already casts, opens the wheel or charges does nothing more. */
	static boolean spare(int slot) {
		KeyMapping k = QUICK[slot];
		return !k.isUnbound() && !k.same(CAST) && !k.same(WHEEL) && !k.same(CHARGE) && !k.same(FISTS);
	}

	/** One of the keys that cast. True while it is down. */
	private static boolean caster(Minecraft mc, int i) {
		KeyMapping key = CASTERS[i];
		// a tap shorter than a tick is only seen by consumeClick
		boolean tapped = false;
		while (key.consumeClick()) tapped = true;
		if (i > 0 && !spare(i - 1)) return false;
		boolean now = (key.isDown() || tapped && !down[i]) && mc.screen == null;
		if (now && !down[i] && holding == null && !SignWheel.on()) {
			Spell s = i == 0 ? selected : Quick.SLOTS[i - 1];
			if (s == null) mc.player.sendOverlayMessage(Component.translatable("zenkai.quick.empty", key.getTranslatedKeyMessage()));
			else if (s == Spell.SIGNS) {
				Aim.follow(mc);
				if (Hud.elements()) SignWheel.start();
				holder = i;
			} else {
				Aim.follow(mc);
				Aim.restart(true);
				send(s.ordinal(), true);
				holding = s.charge > 0 ? s : null;
				holder = i;
			}
		} else if (!now && down[i] && SignWheel.on() && holder == i) SignWheel.stop();
		else if (!now && down[i] && holding != null && holder == i) {
			Aim.follow(mc);
			if (drawing()) Aim.cut(mc);
			send(holding.ordinal(), false);
			holding = null;
		}
		down[i] = now;
		return now;
	}

	/** The signs are complete: the technique starts as if its key had just been pressed, and grows as long as it stays down. */
	static void signed(Minecraft mc, Spell s) {
		Aim.follow(mc);
		send(s.ordinal(), true);
		holding = s.charge > 0 ? s : null;
	}

	/** The elements are not chosen one by one. */
	static Spell signs(Spell s) {
		return s != null && io.github.ismagoat.zenkai.Signs.of(s) != null ? Spell.SIGNS : s;
	}

	/** What the screen talks about: the technique being held, or the chosen one. */
	static Spell current() {
		return holding != null ? holding : selected;
	}

	/** The server took the press: from now on the mouse draws the cut. */
	static boolean drawing() {
		return holding == Spell.DISMANTLE && Hud.charge >= 0;
	}

	/** For the mouse mixin: true when the movement went to the pen. */
	public static boolean draw(double dx, double dy) {
		if (SignWheel.on()) { SignWheel.move(Minecraft.getInstance(), dx, dy); return true; }
		if (!drawing()) return false;
		Aim.draw(dx, dy);
		return true;
	}

	private static void send(int spell, boolean press) {
		if (ClientPlayNetworking.canSend(Net.Cast.TYPE)) ClientPlayNetworking.send(new Net.Cast(spell, press));
	}

	/** Passive of the Infinity: while recharging or untouchable, every enemy nearby shows through walls. */
	public static boolean sees(Entity e) {
		var me = Minecraft.getInstance().player;
		return Hud.has(Art.INFINI) && (Hud.flags & (Engine.FLAG_CHARGING | Engine.FLAG_INFINITY)) != 0 && me != null && e != me
			&& (e instanceof Enemy || e instanceof Player || e instanceof Boss) && e.distanceToSqr(me) < 32 * 32;
	}

	/** null = not summoned. */
	public static Integer tint(int entity) {
		return ClientFx.TINT.get(entity);
	}

	/** For the player model mixin, which lives in another package. */
	public static io.github.ismagoat.zenkai.FxKind pose(int entity) {
		return ClientFx.pose(entity);
	}
}
