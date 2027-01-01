package io.github.ismagoat.zenkai;

import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ZenkaiMod implements ModInitializer {
	public static final String MOD_ID = "zenkai";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		Config.load();
		Net.register();
		Progress.register();
		Magic.register();
		Away.register();
		Servants.register();
		ScrollItem.register();
		Grimoire.register();
		BrewItem.register();
		BookItem.register();
		Boss.register();
		Duel.register();
		Wild.register();
		ZenkaiCommand.register();
		Engine.register();
	}
}
