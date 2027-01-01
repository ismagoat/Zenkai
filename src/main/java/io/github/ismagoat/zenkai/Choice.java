package io.github.ismagoat.zenkai;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

/**
 * What can be known at once: one specific art and one element, two specific arts, or elements only. The physical ones
 * do not count. Reading one scroll too many asks what to forget. A set of arts is a mask, one bit for each ordinal.
 */
final class Choice {
	private Choice() {}

	private static boolean fits(int set) {
		int specific = 0, elements = 0;
		for (Art a : Art.ALL) if ((set >> a.ordinal() & 1) != 0) {
			if (a.kind == Art.Kind.SPECIFIC) specific++;
			else if (a.kind == Art.Kind.ELEMENT) elements++;
		}
		return specific == 0 || specific == 1 && elements <= 1 || specific == 2 && elements == 0;
	}

	/** Every way to make room for an art, forgetting as little as possible. Empty = there is room. */
	static List<Integer> ways(ServerPlayer p, Art a) {
		int known = 0;
		for (Art k : Art.ALL) if ((k.kind == Art.Kind.SPECIFIC || k.kind == Art.Kind.ELEMENT) && Progress.owned(p, k)) known |= 1 << k.ordinal();
		int with = known | 1 << a.ordinal();
		List<Integer> ways = new ArrayList<>();
		if (a.kind == Art.Kind.PHYSICAL || fits(with)) return ways;
		// from the smallest sets to the largest: one that contains another way is not needed
		List<Integer> sets = new ArrayList<>();
		for (int s = known; s > 0; s = s - 1 & known) if (fits(with & ~s)) sets.add(s);
		sets.sort(java.util.Comparator.comparingInt(Integer::bitCount));
		for (int s : sets) if (ways.stream().noneMatch(w -> (w & s) == w)) ways.add(s);
		return ways.size() > 8 ? ways.subList(0, 8) : ways;
	}

	static void ask(ServerPlayer p, Art a, List<Integer> ways) {
		if (ServerPlayNetworking.canSend(p, Net.Choose.TYPE)) ServerPlayNetworking.send(p, new Net.Choose(a.ordinal(), ways.stream().mapToInt(i -> i).toArray()));
	}

	/** The player decided. The scroll must still be there. */
	static void answer(ServerPlayer p, int art, int way) {
		if (art < 0 || art >= Art.ALL.length || !p.isAlive() || !Magic.awake(p)) return;
		Art a = Art.ALL[art];
		if (Progress.owned(p, a) || !ways(p, a).contains(way)) return;
		for (InteractionHand h : InteractionHand.values()) {
			if (!p.getItemInHand(h).is(ScrollItem.ALL.get(a))) continue;
			p.getItemInHand(h).consume(1, p);
			for (Art k : Art.ALL) if ((way >> k.ordinal() & 1) != 0) Progress.forget(p, k);
			Progress.learn(p, a);
			return;
		}
	}
}
