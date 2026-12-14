/** Splits launch arguments the way a shell would, keeping quoted parts together. */
export function splitArgs(text: string): string[] {
	const out: string[] = []
	let current = ''
	let quote: '"' | "'" | null = null
	let started = false
	for (const char of text) {
		if (quote) {
			if (char === quote) quote = null
			else current += char
		} else if (char === '"' || char === "'") {
			quote = char
			started = true
		} else if (/\s/.test(char)) {
			if (started) out.push(current)
			current = ''
			started = false
		} else {
			current += char
			started = true
		}
	}
	if (started) out.push(current)
	return out
}

export function joinArgs(args: string[] | null | undefined): string {
	return (args ?? [])
		.map((arg) => (/[\s"']/.test(arg) || arg === '' ? `"${arg.replace(/"/g, "'")}"` : arg))
		.join(' ')
}
