package dev.kestrel.menu.ui;

import dev.kestrel.menu.platform.Canvas;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

/**
 * When the e4mc mod (added by the launcher's Host button) gives your world a public address, this copies it and
 * shows it for a while, so it is easy to send to friends.
 */
public final class HostBanner {
	private static final Pattern ADDRESS = Pattern.compile("\\b((?:[a-z0-9-]{1,63}\\.){1,4}e4mc\\.link)\\b");
	private static final long SHOW_MS = 15_000;

	private static String address = "";
	private static long shownAt;

	private HostBanner() {}

	/** The address in an e4mc chat line, or null. Looks at the text and at a "copy" click on it. */
	public static String find(Component message) {
		Matcher m = ADDRESS.matcher(message.getString().toLowerCase(java.util.Locale.ROOT));
		if (m.find() && !m.group(1).startsWith("test.")) return m.group(1);
		return copiedAddress(message, 0);
	}

	/** e4mc can hide the address and only offer a "click to copy"; the copy text holds it. */
	private static String copiedAddress(Component part, int depth) {
		if (depth > 8) return null;
		if (part.getStyle().getClickEvent() instanceof ClickEvent.CopyToClipboard copy) {
			Matcher c = ADDRESS.matcher(copy.value().toLowerCase(java.util.Locale.ROOT));
			if (c.find()) return c.group(1);
		}
		for (Component child : part.getSiblings()) {
			String found = copiedAddress(child, depth + 1);
			if (found != null) return found;
		}
		return null;
	}

	/** Called for every chat line. */
	public static void onChat(Component message) {
		String found;
		try {
			found = find(message);
		} catch (RuntimeException e) {
			return;
		}
		if (found == null) return;
		address = found;
		shownAt = System.currentTimeMillis();
		Minecraft.getInstance().keyboardHandler.setClipboard(found);
	}

	public static String address() {
		return address;
	}

	public static void draw(Canvas c) {
		long age = System.currentTimeMillis() - shownAt;
		if (address.isEmpty() || age > SHOW_MS) return;
		float fade = Math.min(1, Math.min(age / 200f, (SHOW_MS - age) / 600f));
		String title = "Friends can join at";
		String hint = "Copied. Send it to your friends: Multiplayer → Direct Connection.";
		int w = Math.max(c.textWidth(address) + 30, c.textWidth(hint) + 20);
		int x = (c.width() - w) / 2;
		int y = 40;
		Draw.round(c, x, y, x + w, y + 44, 8, Draw.alpha(0xF4141418, fade));
		Draw.round(c, x, y, x + 3, y + 44, 2, Draw.alpha(0xFF46C37B, fade));
		c.icon("host", x + 10, y + 7, 10, Draw.alpha(0xFF46C37B, fade));
		c.text(title, x + 24, y + 8, Draw.alpha(0xFFB0B0BA, fade), false);
		c.text(address, x + 10, y + 20, Draw.alpha(0xFFFFFFFF, fade), false);
		c.text(hint, x + 10, y + 32, Draw.alpha(0xFF8A8A96, fade), false);
	}

}
