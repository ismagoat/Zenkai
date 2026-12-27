package io.github.ismagoat.zenkai;

/** Visual effects drawn by the client; the server only says which, where and for how long. */
public enum FxKind {
	HAND_CHARGE, BLUE_ORB, RED_CHARGE, RED_ORB, PURPLE_CHARGE, PURPLE_ORB, INFINITY, SLASH, SLASH_HIT, BLACK_FLASH_READY, BLACK_FLASH,
	HEAL, DOMAIN_VOID, DOMAIN_SHRINE,
	CHARGE, KAME_CHARGE, KAME_BEAM, KI, SSJ, GENKI_CHARGE, GENKI, BLINK,
	RASENGAN, CHIDORI, KATON_CHARGE, FIREBALL, SHOCKWAVE, BLAST, POOF, AMATERASU;

	public static final FxKind[] ALL = values();
}
