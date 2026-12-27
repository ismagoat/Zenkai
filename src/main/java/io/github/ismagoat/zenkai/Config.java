package io.github.ismagoat.zenkai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** config/zenkai.properties, created on first launch. */
public final class Config {
	public static boolean breakBlocks = true;
	public static boolean infiniteEnergy = false;
	public static float damage = 1, maxEnergy = 1000, regen = 1;

	private Config() {}

	static void load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("zenkai.properties");
		Properties p = new Properties();
		try {
			if (Files.exists(file)) try (var in = Files.newBufferedReader(file)) { p.load(in); }
			breakBlocks = Boolean.parseBoolean(p.getProperty("casserLesBlocs", "true").trim());
			infiniteEnergy = Boolean.parseBoolean(p.getProperty("energieInfinie", "false").trim());
			damage = number(p, "multiplicateurDegats", 1, 0, 1000);
			maxEnergy = number(p, "energieMax", 1000, 700, 1_000_000);
			regen = number(p, "multiplicateurRecuperation", 1, 0, 1000);
			if (!Files.exists(file)) Files.writeString(file, """
				# Zenkai - relancer le jeu après une modification
				# Les gros sorts creusent le terrain (coffres et bedrock toujours épargnés)
				casserLesBlocs=true
				# Lancer sans limite, même en survie
				energieInfinie=false
				energieMax=1000
				multiplicateurRecuperation=1.0
				multiplicateurDegats=1.0
				""");
		} catch (IOException | IllegalArgumentException e) {
			ZenkaiMod.LOGGER.warn("Config illisible, valeurs par défaut", e);
		}
	}

	private static float number(Properties p, String key, float def, float min, float max) {
		try {
			float v = Float.parseFloat(p.getProperty(key, "" + def).trim());
			return Float.isNaN(v) ? def : Math.clamp(v, min, max);
		} catch (NumberFormatException e) {
			ZenkaiMod.LOGGER.warn("Valeur invalide pour {}", key);
			return def;
		}
	}
}
