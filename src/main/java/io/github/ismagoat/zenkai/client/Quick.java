package io.github.ismagoat.zenkai.client;

import io.github.ismagoat.zenkai.Spell;
import io.github.ismagoat.zenkai.ZenkaiMod;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/** The two techniques at hand without the wheel, kept in config/zenkai-touches.properties. */
final class Quick {
	/** null = nothing chosen yet. */
	static final Spell[] SLOTS = new Spell[2];

	private Quick() {}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("zenkai-touches.properties");
	}

	static void load() {
		if (!Files.exists(file())) return;
		Properties p = new Properties();
		try (var in = Files.newBufferedReader(file())) {
			p.load(in);
		} catch (IOException | IllegalArgumentException e) {
			ZenkaiMod.LOGGER.warn("Touches rapides illisibles", e);
			return;
		}
		for (int i = 0; i < SLOTS.length; i++) for (Spell s : Spell.ALL) if (s.id.equals(p.getProperty("rapide" + (i + 1)))) SLOTS[i] = ZenkaiClient.signs(s);
	}

	/** A technique is only on one key; if it was on the other, they swap. */
	static void set(int slot, Spell s) {
		if (SLOTS[1 - slot] == s) SLOTS[1 - slot] = SLOTS[slot];
		SLOTS[slot] = s;
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] != null) out.append("rapide").append(i + 1).append('=').append(SLOTS[i].id).append('\n');
		try {
			Files.writeString(file(), out);
		} catch (IOException e) {
			ZenkaiMod.LOGGER.warn("Touches rapides non enregistrées", e);
		}
	}
}
