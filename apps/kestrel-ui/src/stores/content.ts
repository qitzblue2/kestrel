import { computed, ref, shallowRef } from 'vue'

import {
	type AnnouncementPlace,
	emptyContent,
	type KestrelContent,
	liveContent,
	sanitizeContent,
} from '@/content/schema'
import { launcher } from '@/engine/api'

const raw = shallowRef<KestrelContent>(emptyContent())

/** What the admin app published, with switched-off items left out. */
export const content = computed(() => liveContent(raw.value))

/** Shows the copy from last time straight away, then fetches the newest in the background. */
export async function loadContent(): Promise<void> {
	try {
		const cached = await launcher.content(false)
		if (cached) raw.value = sanitizeContent(cached)
	} catch (error) {
		console.warn('Could not read saved content', error)
	}
	try {
		const fresh = await launcher.content(true)
		if (fresh) raw.value = sanitizeContent(fresh)
	} catch (error) {
		console.warn('Could not download content', error)
	}
}

const CONTENT_EVERY_MS = 15 * 60 * 1000

/** Fetches new content now and then, so changes from the admin app show up without a restart. */
export function keepContentFresh(): void {
	window.setInterval(() => {
		launcher
			.content(true)
			.then((fresh) => {
				if (fresh) raw.value = sanitizeContent(fresh)
			})
			.catch((error) => console.warn('Could not download content', error))
	}, CONTENT_EVERY_MS)
}

// Announcements the player closed stay closed, wherever they were shown.
const DISMISSED_KEY = 'kestrel.dismissedAnnouncements'
const dismissed = ref<string[]>(readDismissed())

function readDismissed(): string[] {
	try {
		const value = JSON.parse(localStorage.getItem(DISMISSED_KEY) ?? '[]')
		return Array.isArray(value) ? value.filter((v) => typeof v === 'string').slice(-200) : []
	} catch {
		return []
	}
}

export function dismissAnnouncement(id: string): void {
	dismissed.value = [...dismissed.value, id]
	localStorage.setItem(DISMISSED_KEY, JSON.stringify(dismissed.value))
}

/** Live announcements for one place that the player has not closed. */
export function announcementsFor(place: AnnouncementPlace) {
	return computed(() =>
		content.value.announcements.filter(
			(a) => a.places.includes(place) && !dismissed.value.includes(a.id),
		),
	)
}
