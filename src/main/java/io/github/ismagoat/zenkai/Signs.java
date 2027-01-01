package io.github.ismagoat.zenkai;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The hand signs of the elements: each technique is a series of sides, always the same. None begins with the whole of
 * another one, and two sides in a row are never the same. An inverted technique is another one done backwards.
 */
public final class Signs {
	public static final int UP = 0, RIGHT = 1, DOWN = 2, LEFT = 3;
	private static final Map<Spell, int[]> ALL = new EnumMap<>(Spell.class);

	static {
		put(Spell.FIRE, "URD");
		put(Spell.KATON, "URLD");
		put(Spell.AMATERASU, "ULRDU");
		put(Spell.SUN, "ULURDLU");
		put(Spell.THUNDER, "UDU");
		put(Spell.CHIDORI, "UDLDR");
		put(Spell.KIRIN, "UDRULDU");
		put(Spell.WATER, "LDR");
		put(Spell.WAVE, "LDLR");
		put(Spell.WATER_PRISON, "LURDL");
		put(Spell.TSUNAMI, "LRDULRD");
		put(Spell.WIND, "RLR");
		put(Spell.RASENGAN, "RDLU");
		put(Spell.SHINRA_TENSEI, "RLURD");
		put(Spell.RASENSHURIKEN, "RDLRULD");
		put(Spell.EARTH, "DUD");
		put(Spell.SPIKES, "DULU");
		put(Spell.QUAKE, "DLRDU");
		put(Spell.CHIBAKU, "DURDLUR");
		put(Spell.MAGIC, "DLURDRUL");
		put(Spell.DOMAIN_CATACLYSM, "RULDRULDUD");
		back(Spell.FROST, Spell.KATON);
		back(Spell.PARALYSIS, Spell.CHIDORI);
		back(Spell.DROUGHT, Spell.WAVE);
		back(Spell.ATTRACTION, Spell.SHINRA_TENSEI);
		back(Spell.SWALLOW, Spell.QUAKE);
	}

	private Signs() {}

	private static void put(Spell s, String sides) {
		ALL.put(s, sides.chars().map("URDL"::indexOf).toArray());
	}

	private static void back(Spell s, Spell of) {
		int[] a = ALL.get(of), b = new int[a.length];
		for (int i = 0; i < a.length; i++) b[i] = a[a.length - 1 - i];
		ALL.put(s, b);
	}

	/** null = this technique is chosen on the wheel. */
	public static int[] of(Spell s) {
		return ALL.get(s);
	}

	/** Every technique that begins with these sides; the one they complete, if any, is alone. */
	public static List<Spell> after(List<Integer> sides) {
		List<Spell> list = new ArrayList<>();
		ALL.forEach((s, want) -> {
			if (want.length < sides.size()) return;
			for (int i = 0; i < sides.size(); i++) if (want[i] != sides.get(i)) return;
			list.add(s);
		});
		return list;
	}

	/** The first technique of an element: its scroll shows the signs. */
	public static Spell first(Art a) {
		for (Spell s : Spell.ALL) if (s.art == a && ALL.containsKey(s)) return s;
		return null;
	}
}
