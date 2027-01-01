package io.github.ismagoat.zenkai;

/** The gestures of close combat, for the players and for whoever learnt to fight like them. */
public enum Hit {
	RIGHT(9, false, 3, 1),
	LEFT(9, false, 3, 1),
	/** Right, then left. */
	DOUBLE(14, true, 3, 1, 8, 1),
	KICK(11, false, 4, 1.5F),
	/** Right, then left, then the kick. */
	TRIPLE(20, true, 3, 1, 8, 1, 14, 1.5F),
	SWEEP(11, false, 4, 0.8F),
	/** Right, left, sweep, kick. */
	QUAD(26, true, 3, 1, 8, 1, 14, 0.8F, 20, 1.5F),
	/** Caught by the arm, then the other hand in the face. RIGHT = the right hand strikes. */
	COUNTER_RIGHT(16, true, 8, 2.5F),
	COUNTER_LEFT(16, true, 8, 2.5F),
	/** Answer to a sweep: a jump, and a kick that turns. */
	TATSU(18, true, 5, 2.5F),
	ROLL_FRONT(9, false),
	ROLL_BACK(9, false),
	ROLL_LEFT(9, false),
	ROLL_RIGHT(9, false),
	/** Hand signs, in the order of the sides (see Signs). */
	SIGN_UP(40, false),
	SIGN_RIGHT(40, false),
	SIGN_DOWN(40, false),
	SIGN_LEFT(40, false);

	public static final Hit[] ALL = values();

	/** Ticks the gesture lasts. */
	public final int ticks;
	/** Tick at which each blow of it lands. */
	public final int[] at;
	/** Share of the damage of one punch, for each blow. */
	public final float[] power;
	/** Several blows in one: cannot be countered. */
	public final boolean combo;

	/** blows = tick, power, tick, power... */
	Hit(int ticks, boolean combo, float... blows) {
		this.ticks = ticks;
		this.combo = combo;
		at = new int[blows.length / 2];
		power = new float[at.length];
		for (int i = 0; i < at.length; i++) {
			at[i] = (int) blows[2 * i];
			power[i] = blows[2 * i + 1];
		}
	}

	/** A gesture is made of single ones: which one is the blow number i. */
	public Hit part(int i) {
		return switch (this) {
			case DOUBLE, TRIPLE, QUAD -> i == 0 ? RIGHT : i == 1 ? LEFT : this == QUAD && i == 2 ? SWEEP : KICK;
			default -> this;
		};
	}

	public boolean roll() {
		return ordinal() >= ROLL_FRONT.ordinal() && !sign();
	}

	public boolean sign() {
		return ordinal() >= SIGN_UP.ordinal();
	}

	public static Hit sign(int side) {
		return ALL[SIGN_UP.ordinal() + side];
	}
}
