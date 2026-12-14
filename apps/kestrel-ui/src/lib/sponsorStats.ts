// Anonymous sponsor counts. The engine sends them only when the player allows it and the admin
// has set up the statistics service; here views are counted once per launcher session.

import { launcher, type SponsorEvent, type SponsorPlace } from '@/engine/api'

const viewed = new Set<string>()

export function countSponsor(sponsorId: string, event: SponsorEvent, place: SponsorPlace): void {
	if (event === 'view') {
		const key = `${sponsorId}|${place}`
		if (viewed.has(key)) return
		viewed.add(key)
	}
	void launcher.sponsorEvent(sponsorId, event, place).catch(() => undefined)
}
