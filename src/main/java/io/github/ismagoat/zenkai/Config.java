package io.github.ismagoat.zenkai;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** config/zenkai.properties, created on first launch. */
public final class Config {
	public static boolean breakBlocks = true;
	public static boolean infiniteEnergy = false, unlockAll = false;
	public static float damage = 1, maxEnergy = 1000, regen = 1, mastery = 1;

	private static final String SURVIVAL = """
		# Tous les sorts innés ouverts et à pleine puissance, même en survie
		toutDebloquer=false
		# Vitesse de progression de la maîtrise et du niveau général
		multiplicateurMaitrise=1.0
		""";

	private Config() {}

	static void load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("zenkai.properties");
		Properties p = new Properties();
		try {
			if (Files.exists(file)) try (var in = Files.newBufferedReader(file)) { p.load(in); }
			breakBlocks = Boolean.parseBoolean(p.getProperty("casserLesBlocs", "true").trim());
			infiniteEnergy = Boolean.parseBoolean(p.getProperty("energieInfinie", "false").trim());
			unlockAll = Boolean.parseBoolean(p.getProperty("toutDebloquer", "false").trim());
			mastery = number(p, "multiplicateurMaitrise", 1, 0, 1000);
			damage = number(p, "multiplicateurDegats", 1, 0, 1000);
			maxEnergy = number(p, "energieMax", 1000, 1000, 1_000_000);
			regen = number(p, "multiplicateurRecuperation", 1, 0, 1000);
			if (!Files.exists(file)) Files.writeString(file, """
				# Zenkai - relancer le jeu après une modification
				# Les gros sorts creusent le terrain (coffres et bedrock toujours épargnés)
				casserLesBlocs=true
				# Lancer sans limite, même en survie
				energieInfinie=false
				# Réserve vers le niveau général 25 (30 % au niveau 1, 300 % au niveau 50, 1000 % au niveau 100)
				energieMax=1000
				multiplicateurRecuperation=1.0
				multiplicateurDegats=1.0
				""" + SURVIVAL);
			else {
				// options added since the file was made
				if (!p.containsKey("toutDebloquer")) Files.writeString(file, "\n" + SURVIVAL, java.nio.file.StandardOpenOption.APPEND);
			}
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
