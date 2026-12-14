import { ref } from 'vue'

export const paletteOpen = ref(false)

export function openPalette(): void {
	paletteOpen.value = true
}

export function closePalette(): void {
	paletteOpen.value = false
}

/** Scores how well `query` matches `text`: higher is better, 0 means no match. */
export function matchScore(text: string, query: string): number {
	const haystack = text.toLowerCase()
	const needle = query.trim().toLowerCase()
	if (!needle) return 1
	if (haystack.startsWith(needle)) return 100 - haystack.length * 0.01
	const index = haystack.indexOf(needle)
	if (index >= 0) return 60 - index * 0.1
	let position = 0
	for (const char of needle) {
		position = haystack.indexOf(char, position)
		if (position < 0) return 0
		position += 1
	}
	return 20
}
