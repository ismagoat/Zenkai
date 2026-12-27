package io.github.ismagoat.zenkai;

/** Every spell, in wheel order. The ordinal is what goes over the network. */
public enum Spell {
	BLUE("blue", School.JJK, 0xFF3D7BFF, 120, 100, 40),
	RED("red", School.JJK, 0xFFFF2B3A, 160, 80, 40),
	PURPLE("purple", School.JJK, 0xFFB04CFF, 450, 300, 60),
	INFINITY("infinity", School.JJK, 0xFF9FE8FF, 40, 20, 0),
	DISMANTLE("dismantle", School.JJK, 0xFFFFE3E3, 120, 16, 30),
	BLACK_FLASH("black_flash", School.JJK, 0xFFE0102A, 100, 60, 0),
	HEAL("heal", School.JJK, 0xFFE9FFD0, 200, 160, 0),
	DOMAIN_VOID("domain_void", School.JJK, 0xFF7F6BFF, 700, 900, 0),
	DOMAIN_SHRINE("domain_shrine", School.JJK, 0xFFC4101A, 700, 900, 0),

	KAMEHAMEHA("kamehameha", School.DBZ, 0xFF58C8FF, 300, 80, 60),
	KI_BLAST("ki_blast", School.DBZ, 0xFFFFE25A, 60, 10, 30),
	SUPER_SAIYAN("super_saiyan", School.DBZ, 0xFFFFC91F, 100, 40, 0),
	GENKIDAMA("genkidama", School.DBZ, 0xFF9FF0FF, 550, 400, 100),
	TELEPORT("teleport", School.DBZ, 0xFFFF9A3D, 60, 15, 0),

	RASENGAN("rasengan", School.NARUTO, 0xFF5FB4FF, 120, 80, 40),
	CHIDORI("chidori", School.NARUTO, 0xFFA8D8FF, 150, 100, 30),
	KATON("katon", School.NARUTO, 0xFFFF7A1A, 120, 60, 40),
	SHINRA_TENSEI("shinra_tensei", School.NARUTO, 0xFFE8E8FF, 250, 160, 40),
	CLONES("clones", School.NARUTO, 0xFFFFB347, 200, 300, 0),
	AMATERASU("amaterasu", School.NARUTO, 0xFF5A1030, 200, 160, 0);

	public enum School { JJK, DBZ, NARUTO }

	/**
	 * Second stage of a charged attack, only after full power: a pause long enough to let go in time,
	 * then the ticks during which the destruction of the terrain grows.
	 */
	public static final int PAUSE = 12, RUIN = 40;
	public static final Spell[] ALL = values();

	public final String id;
	public final School school;
	public final int color, cost, cooldown;
	/** Ticks to hold the key for full power, no block broken yet; 0 = cast at once. cost and cooldown are those of full power. */
	public final int charge;

	Spell(String id, School school, int color, int cost, int cooldown, int charge) {
		this.id = id;
		this.school = school;
		this.color = color;
		this.cost = cost;
		this.cooldown = cooldown;
		this.charge = charge;
	}

	public float power(int held) {
		return Math.min(1, held / (float) charge);
	}

	/** 0 until the second stage, 1 when the destruction is complete. */
	public float ruin(int held) {
		return Math.clamp((held - charge - PAUSE) / (float) RUIN, 0F, 1F);
	}

	public int fullCharge() {
		return charge + PAUSE + RUIN;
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
