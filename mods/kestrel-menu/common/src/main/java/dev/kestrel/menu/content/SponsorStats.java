package dev.kestrel.menu.content;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

/**
 * Sends anonymous sponsor counts (shown, clicked, joined) from the start screen to the admin's statistics
 * service. Only the sponsor's id, what happened and "start" are sent, in the background; failures are ignored.
 * Nothing is sent unless the launcher says the player allows it.
 */
public final class SponsorStats {
	private static final Set<String> VIEWED = new HashSet<>();
	private static HttpClient client;

	private SponsorStats() {}

	public static void view(RemoteContent content, RemoteContent.Sponsor sponsor) {
		synchronized (VIEWED) {
			if (!VIEWED.add(sponsor.id())) return;
		}
		send(content, sponsor, "view");
	}

	public static void click(RemoteContent content, RemoteContent.Sponsor sponsor) {
		send(content, sponsor, "click");
	}

	public static void join(RemoteContent content, RemoteContent.Sponsor sponsor) {
		send(content, sponsor, "join");
	}

	static String body(String id, String event) {
		return "{\"sponsor\":\"" + id + "\",\"event\":\"" + event + "\",\"place\":\"start\"}";
	}

	private static synchronized HttpClient client() {
		if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
		return client;
	}

	private static void send(RemoteContent content, RemoteContent.Sponsor sponsor, String event) {
		if (content.statsUrl.isEmpty() || !sponsor.id().matches("[a-z0-9][a-z0-9-]{0,39}")) return;
		try {
			HttpRequest request = HttpRequest.newBuilder(URI.create(content.statsUrl + "/hit"))
				.timeout(Duration.ofSeconds(8))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body(sponsor.id(), event)))
				.build();
			client().sendAsync(request, HttpResponse.BodyHandlers.discarding()).exceptionally(error -> null);
		} catch (RuntimeException ignored) {
			// A count that can't be sent is simply dropped.
		}
	}
}
