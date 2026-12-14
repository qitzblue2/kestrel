package dev.kestrel.menu.feature.hud;

import java.util.ArrayDeque;
import java.util.Deque;

/** Remembers recent mouse clicks so CPS can be shown. Fed by a mixin on the mouse handler. */
public final class Clicks {
	private static final Deque<Long> LEFT = new ArrayDeque<>();
	private static final Deque<Long> RIGHT = new ArrayDeque<>();

	private Clicks() {}

	public static synchronized void record(int button) {
		long now = System.currentTimeMillis();
		if (button == 0) LEFT.addLast(now);
		else if (button == 1) RIGHT.addLast(now);
	}

	private static int count(Deque<Long> clicks) {
		long cutoff = System.currentTimeMillis() - 1000;
		while (!clicks.isEmpty() && clicks.peekFirst() < cutoff) clicks.removeFirst();
		return clicks.size();
	}

	public static synchronized int left() {
		return count(LEFT);
	}

	public static synchronized int right() {
		return count(RIGHT);
	}
}
