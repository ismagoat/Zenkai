package io.github.ismagoat.zenkai;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** /zenkai apprendre art, /zenkai gardien art, /zenkai carte art, /zenkai maitrise niveau [art], /zenkai niveau general (0 = closed chakras): for whoever may use cheats. */
final class ZenkaiCommand {
	private ZenkaiCommand() {}

	static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
			var learn = Commands.literal("apprendre");
			var keeper = Commands.literal("gardien");
			var map = Commands.literal("carte");
			var level = Commands.argument("niveau", IntegerArgumentType.integer(1, Progress.MAX)).executes(c -> master(c, null));
			for (Art a : Art.ALL) {
				if (a.kind == Art.Kind.UNION || a == Art.BARRIERE) continue;
				learn.then(Commands.literal(a.id).executes(c -> {
					Magic.awaken(c.getSource().getPlayerOrException());
					if (a == Art.INVERSION) Progress.invert(c.getSource().getPlayerOrException());
					else Progress.learn(c.getSource().getPlayerOrException(), a);
					return 1;
				}));
				if (a.guarded()) keeper.then(Commands.literal(a.id).executes(c -> {
					var p = c.getSource().getPlayerOrException();
					return Arena.is(p.level()) || Duel.appear(p.level(), p.position().add(Spells.flat(p).scale(3)), a) == null ? 0 : 1;
				}));
				if (a.guarded()) map.then(Commands.literal(a.id).executes(c -> {
					var p = c.getSource().getPlayerOrException();
					p.getInventory().add(Wild.map(p.level().getServer().overworld(), a));
					return 1;
				}));
				if (!a.single()) level.then(Commands.literal(a.id).executes(c -> master(c, a)));
			}
			dispatcher.register(Commands.literal("zenkai").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(learn).then(keeper).then(map)
				.then(Commands.literal("maitrise").then(level))
				.then(Commands.literal("niveau").then(Commands.argument("general", IntegerArgumentType.integer(0, Magic.MAX)).executes(c -> {
					int l = IntegerArgumentType.getInteger(c, "general");
					Magic.force(c.getSource().getPlayerOrException(), l);
					return l;
				}))));
		});
	}

	/** art = null: the one used last. */
	private static int master(CommandContext<CommandSourceStack> c, Art art) throws CommandSyntaxException {
		var p = c.getSource().getPlayerOrException();
		Art a = art == null ? Progress.artOf(p) : art;
		if (a == null) {
			c.getSource().sendFailure(Component.translatable("zenkai.no_art"));
			return 0;
		}
		Component name = Component.translatable("zenkai.art." + a.id);
		if (!Progress.learned(p, a)) {
			c.getSource().sendFailure(Component.translatable("zenkai.unknown", name));
			return 0;
		}
		int level = IntegerArgumentType.getInteger(c, "niveau");
		Progress.setXp(p, a, Progress.total(level));
		c.getSource().sendSuccess(() -> Component.translatable("zenkai.level_up", name, level), false);
		return level;
	}
}
