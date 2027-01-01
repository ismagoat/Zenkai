package io.github.ismagoat.zenkai;

/** What a sorcerer masters. Its techniques are the spells that name it, and each art has its own passive. */
public enum Art {
	/** Six Eyes: sees enemies through walls while recharging or behind Infinity (client side). */
	INFINI("infini", 0xFF6FA8FF, false),
	/** Bloodlust: killing with a technique heals. */
	TRANCHANT("tranchant", 0xFFE0303A, false),
	/** Bleeding: whoever its techniques hurt goes on bleeding. */
	SANG("sang", 0xFFD01830, false),
	/** Child of the night: hits harder in the dark. */
	OMBRES("ombres", 0xFF8A5CF0, true),
	/** Void walker: no fall damage. */
	END("end", 0xFFD67BE8, true),
	/** An eye for an eye: part of a blow goes back to whoever gave it. */
	JUGEMENT("jugement", 0xFFE0B87A, true),
	/** Speed of light: always faster. */
	LUMIERE("lumiere", 0xFFFFF3A8, true),
	/** Recycling: killing with a technique gives energy back. */
	DIGITAL("digital", 0xFF35E06A, true),
	/** Fire does not hurt. */
	FEU("feu", 0xFFFF7A1A, Kind.ELEMENT),
	/** Endurance: energy comes back twice as fast, and lightning does not hurt. */
	FOUDRE("foudre", 0xFFFFE84A, Kind.ELEMENT),
	/** Breathes under water, and heals in it. */
	EAU("eau", 0xFF4FA8FF, Kind.ELEMENT),
	/** Light as a feather: no fall damage. */
	VENT("vent", 0xFFB8FFE0, Kind.ELEMENT),
	/** Rock: more armour, and hard to push. */
	TERRE("terre", 0xFFB08050, Kind.ELEMENT),
	/** Zenkai: the lower the health, the harder the hits. */
	ENERGIE("energie", 0xFFFFC91F, Kind.PHYSICAL),
	CLONAGE("clonage", 0xFFFFB347, Kind.PHYSICAL),
	DEPLACEMENT("deplacement", 0xFFFF9A3D, Kind.PHYSICAL),
	/** The five elements in one body: comes by itself to whoever has them all. */
	AVATAR("avatar", 0xFF60E0FF, Kind.UNION),
	/** Won in a duel by whoever came back from half a heart: heals, and opens the inverted techniques. */
	INVERSION("inversion", 0xFFE9FFD0, Kind.PHYSICAL),
	/** Comes with the general level. */
	BARRIERE("barriere", 0xFF9FD8FF, Kind.PHYSICAL);

	/** How many can be known at once depends on it (see Choice). */
	public enum Kind { SPECIFIC, ELEMENT, PHYSICAL, UNION }

	public static final Art[] ALL = values();

	public final String id;
	public final int color;
	/** Few of its techniques hurt by themselves, so ordinary blows teach it too. */
	public final boolean melee;
	public final Kind kind;

	Art(String id, int color, boolean melee) {
		this(id, color, melee, Kind.SPECIFIC);
	}

	Art(String id, int color, Kind kind) {
		this(id, color, false, kind);
	}

	Art(String id, int color, boolean melee, Kind kind) {
		this.id = id;
		this.color = color;
		this.melee = melee;
		this.kind = kind;
	}

	/** No mastery of its own: it follows the general level. */
	public boolean single() {
		return chest() || this == INVERSION || this == BARRIERE;
	}

	/** Its scroll is found in the chests of the world. */
	public boolean chest() {
		return this == CLONAGE || this == DEPLACEMENT;
	}

	/** Has a scroll. */
	public boolean scroll() {
		return kind != Kind.UNION && this != INVERSION && this != BARRIERE;
	}

	/** Somebody guards its scroll. */
	public boolean guarded() {
		return !single() && kind != Kind.UNION;
	}

	public static Art byId(String id) {
		for (Art a : ALL) if (a.id.equals(id)) return a;
		// what it was called in older worlds
		if (id.equals("esprit")) return SANG;
		return null;
	}
}
