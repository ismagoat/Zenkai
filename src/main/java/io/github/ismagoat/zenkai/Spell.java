package io.github.ismagoat.zenkai;

/** Every technique, grouped by innate art and in the order they are learned. The ordinal is what goes over the network. */
public enum Spell {
	BLUE("blue", Art.INFINI, 1, 0xFF3D7BFF, 120, 100, 40),
	INFINITY("infinity", Art.INFINI, 10, 0xFF9FE8FF, 40, 20, 0),
	RED("red", Art.INFINI, 20, 0xFFFF2B3A, 160, 80, 40),
	PURPLE("purple", Art.INFINI, 25, 0xFFB04CFF, 450, 300, 60),
	DOMAIN_VOID("domain_void", Art.INFINI, 30, 0xFF7F6BFF, 700, 900, 50),

	DISMANTLE("dismantle", Art.TRANCHANT, 1, 0xFFFFE3E3, 100, 14, 30),
	BLACK_FLASH("black_flash", Art.TRANCHANT, 5, 0xFFE0102A, 100, 60, 0),
	CLEAVE("cleave", Art.TRANCHANT, 14, 0xFFFF5A5A, 180, 100, 0),
	GASH("gash", Art.TRANCHANT, 17, 0xFFFF8A8A, 160, 120, 0),
	FLURRY("flurry", Art.TRANCHANT, 20, 0xFFFFB0B0, 160, 24, 30),
	SUTURE("suture", Art.TRANCHANT, 20, 0xFFC8FFD8, 220, 300, 0),
	DISSECTION("dissection", Art.TRANCHANT, 25, 0xFFFF3030, 300, 200, 0),
	DOMAIN_SHRINE("domain_shrine", Art.TRANCHANT, 30, 0xFFC4101A, 700, 900, 50),

	BLOOD_BLADES("blood_blades", Art.SANG, 1, 0xFFD01830, 0, 40, 30),
	BLOOD_ARMOR("blood_armor", Art.SANG, 8, 0xFFB01020, 0, 500, 0),
	PIERCING_BLOOD("piercing_blood", Art.SANG, 18, 0xFFFF3040, 0, 120, 50),
	TRANSFUSION("transfusion", Art.SANG, 20, 0xFFFF9AA8, 0, 100, 0),
	DOMAIN_BLOOD("domain_blood", Art.SANG, 30, 0xFFC01028, 700, 900, 50),

	EXTRACT("extract", Art.OMBRES, 1, 0xFFB48CFF, 40, 20, 0),
	ARISE("arise", Art.OMBRES, 3, 0xFF7A3CFF, 200, 500, 0),
	DARKNESS("darkness", Art.OMBRES, 15, 0xFF5A4A80, 250, 500, 0),
	BLACK_LASER("black_laser", Art.OMBRES, 20, 0xFF9A50D8, 340, 120, 60),
	ABSORB("absorb", Art.OMBRES, 20, 0xFFD0B0FF, 60, 200, 0),
	DOMAIN_SHADOWS("domain_shadows", Art.OMBRES, 30, 0xFFB01030, 700, 900, 50),

	LEVITATE("levitate", Art.END, 1, 0xFFE8A8FF, 80, 40, 0),
	DODGE("dodge", Art.END, 8, 0xFFB050E0, 180, 500, 0),
	BREATH("breath", Art.END, 15, 0xFFE060D0, 220, 160, 0),
	PORTALS("portals", Art.END, 20, 0xFFC070FF, 120, 30, 0),
	RECALL("recall", Art.END, 20, 0xFFFFC8FF, 140, 120, 0),
	DOMAIN_PALACE("domain_palace", Art.END, 30, 0xFF9A60C8, 700, 900, 50),

	MIRROR("mirror", Art.JUGEMENT, 1, 0xFFFFE0A8, 120, 700, 0),
	DEFENSE("defense", Art.JUGEMENT, 8, 0xFFFF9A5A, 150, 700, 0),
	REQUIEM("requiem", Art.JUGEMENT, 18, 0xFFE8D8FF, 450, 1600, 0),
	GRACE("grace", Art.JUGEMENT, 20, 0xFFFFF6D8, 200, 300, 0),
	DOMAIN_COURT("domain_court", Art.JUGEMENT, 30, 0xFFFFD36A, 700, 900, 50),

	FLASHBANG("flashbang", Art.LUMIERE, 1, 0xFFFFFFFF, 80, 100, 0),
	HASTE("haste", Art.LUMIERE, 8, 0xFFFFF08A, 180, 500, 0),
	HOLOGRAM("hologram", Art.LUMIERE, 14, 0xFFFFE8B0, 150, 500, 0),
	LASER("laser", Art.LUMIERE, 18, 0xFFFF4060, 280, 80, 50),
	HALT("halt", Art.LUMIERE, 20, 0xFFFFFAE0, 320, 500, 0),
	DOMAIN_STAIRS("domain_stairs", Art.LUMIERE, 30, 0xFFFFF6C8, 700, 1000, 50),

	MANIPULATE("manipulate", Art.DIGITAL, 1, 0xFF7FFFA8, 100, 60, 0),
	CHEAT("cheat", Art.DIGITAL, 5, 0xFFB8FF50, 0, 200, 0),
	CORRUPT("corrupt", Art.DIGITAL, 15, 0xFF20C050, 350, 400, 0),
	UNDO("undo", Art.DIGITAL, 20, 0xFFA8FFD0, 260, 400, 0),
	DOMAIN_MATRIX("domain_matrix", Art.DIGITAL, 30, 0xFF35E06A, 700, 1600, 50),

	FIRE("fire", Art.FEU, 1, 0xFFFF7A1A, 120, 60, 30),
	KATON("katon", Art.FEU, 10, 0xFFFF7A1A, 120, 60, 40),
	AMATERASU("amaterasu", Art.FEU, 22, 0xFF5A1030, 200, 160, 0),
	FROST("frost", Art.FEU, 20, 0xFFBFEFFF, 220, 260, 0),
	SUN("sun", Art.FEU, 30, 0xFFFFA020, 550, 500, 100),

	THUNDER("thunder", Art.FOUDRE, 1, 0xFFFFF060, 160, 60, 30),
	CHIDORI("chidori", Art.FOUDRE, 15, 0xFFA8D8FF, 150, 100, 30),
	PARALYSIS("paralysis", Art.FOUDRE, 20, 0xFFFFF9B0, 180, 240, 0),
	KIRIN("kirin", Art.FOUDRE, 30, 0xFFBFE0FF, 550, 500, 80),

	WATER("water", Art.EAU, 1, 0xFF4FA8FF, 150, 240, 0),
	WAVE("wave", Art.EAU, 10, 0xFF3F9CFF, 160, 100, 30),
	WATER_PRISON("water_prison", Art.EAU, 18, 0xFF6FC0FF, 220, 400, 0),
	DROUGHT("drought", Art.EAU, 20, 0xFFE0C890, 220, 260, 0),
	TSUNAMI("tsunami", Art.EAU, 30, 0xFF2F80E8, 550, 500, 80),

	WIND("wind", Art.VENT, 1, 0xFFD8FFF0, 100, 50, 25),
	RASENGAN("rasengan", Art.VENT, 10, 0xFF5FB4FF, 120, 80, 40),
	ATTRACTION("attraction", Art.VENT, 20, 0xFFC8FFE8, 200, 160, 0),
	SHINRA_TENSEI("shinra_tensei", Art.VENT, 22, 0xFFE8E8FF, 250, 160, 40),
	RASENSHURIKEN("rasenshuriken", Art.VENT, 30, 0xFFA8E8FF, 550, 500, 80),

	EARTH("earth", Art.TERRE, 1, 0xFFB08050, 100, 160, 0),
	SPIKES("spikes", Art.TERRE, 10, 0xFFC09060, 160, 100, 30),
	QUAKE("quake", Art.TERRE, 18, 0xFF9A6A3C, 220, 200, 40),
	SWALLOW("swallow", Art.TERRE, 20, 0xFF7A5A34, 220, 260, 0),
	CHIBAKU("chibaku", Art.TERRE, 30, 0xFF7A50A0, 550, 600, 100),

	MAGIC("magic", Art.AVATAR, 1, 0xFFFFD9FF, 500, 300, 80),
	DOMAIN_CATACLYSM("domain_cataclysm", Art.AVATAR, 30, 0xFF60E0FF, 700, 1200, 50),

	KI_BLAST("ki_blast", Art.ENERGIE, 1, 0xFFFFE25A, 60, 10, 30),
	KAMEHAMEHA("kamehameha", Art.ENERGIE, 10, 0xFF58C8FF, 300, 80, 60),
	GENKIDAMA("genkidama", Art.ENERGIE, 30, 0xFF9FF0FF, 550, 400, 100),

	CLONES("clones", Art.CLONAGE, 1, 0xFFFFB347, 200, 300, 0),
	TELEPORT("teleport", Art.DEPLACEMENT, 1, 0xFFFF9A3D, 60, 15, 0),

	HEAL("heal", Art.INVERSION, 1, 0xFFE9FFD0, 200, 160, 0),
	HEAL_OTHER("heal_other", Art.INVERSION, 1, 0xFFC8FFB0, 200, 100, 0),
	BARRIER("barrier", Art.BARRIERE, 1, 0xFF9FD8FF, 60, 20, 0),
	ZONE("zone", Art.BARRIERE, 9, 0xFF7FE8FF, 300, 600, 0),

	/** Not a technique: chosen on the wheel, it opens the hand signs of the elements. */
	SIGNS("signs", Art.AVATAR, 99, 0xFF9FD0FF, 0, 0, 0);

	/**
	 * Second stage of a charged attack, only after full power: a pause long enough to let go in time,
	 * then the ticks during which the destruction of the terrain grows.
	 */
	public static final int PAUSE = 12, RUIN = 40;
	public static final Spell[] ALL = values();

	public final String id;
	public final Art art;
	/** Mastery of the art needed in survival. */
	public final int level;
	public final int color, cost, cooldown;
	/** Ticks to hold the key for full power (for a domain, for its full size), no block broken yet; 0 = cast at once. cost and cooldown are those of full power. */
	public final int charge;

	Spell(String id, Art art, int level, int color, int cost, int cooldown, int charge) {
		this.id = id;
		this.art = art;
		this.level = level;
		this.color = color;
		this.cost = cost;
		this.cooldown = cooldown;
		this.charge = charge;
	}

	public boolean domain() {
		return id.startsWith("domain_");
	}

	/** The last technique of an art without domain. Like the domains, it also asks for the general level that opens them. */
	public boolean supreme() {
		return this == SUN || this == KIRIN || this == TSUNAMI || this == RASENSHURIKEN || this == CHIBAKU || this == GENKIDAMA;
	}

	/** Only for those who master the inversion. */
	public boolean inverted() {
		return switch (this) {
			case RED, PURPLE, SUTURE, TRANSFUSION, ABSORB, RECALL, GRACE, HALT, UNDO, FROST, PARALYSIS, DROUGHT, ATTRACTION, SWALLOW -> true;
			default -> false;
		};
	}

	/** Health points it takes from its caster at full power: blood is not paid with energy. */
	public float blood() {
		return switch (this) {
			case BLOOD_BLADES -> 3;
			case BLOOD_ARMOR -> 5;
			case PIERCING_BLOOD -> 6;
			case TRANSFUSION -> 8;
			default -> 0;
		};
	}

	public boolean last() {
		return domain() || supreme();
	}

	public float power(int held) {
		return Math.min(1, held / (float) charge);
	}

	/** 0 until the second stage, 1 when the destruction is complete. */
	public float ruin(int held) {
		return domain() ? 0 : Math.clamp((held - charge - PAUSE) / (float) RUIN, 0F, 1F);
	}

	public int fullCharge() {
		return domain() ? charge : charge + PAUSE + RUIN;
	}

	/** Energy for the next tick of charge. The destruction costs half as much again. */
	public float chargeCost(int held) {
		if (held < charge) return (cost - startCost()) / charge;
		return held < charge + PAUSE ? 0 : cost * 0.5F / RUIN;
	}

	/** Energy needed to start: a charged attack takes the rest while it grows. */
	public float startCost() {
		return charge > 0 ? cost * 0.3F : cost;
	}
}
