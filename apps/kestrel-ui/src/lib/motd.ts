// Turns a server's description (a chat component, or text with § colour codes) into coloured
// runs of plain text. Only text and colours are kept: no click events, links or fonts.

export interface MotdRun {
	text: string
	color: string | null
	bold: boolean
}

const CODE_COLORS: Record<string, string> = {
	'0': '#000000',
	'1': '#0000aa',
	'2': '#00aa00',
	'3': '#00aaaa',
	'4': '#aa0000',
	'5': '#aa00aa',
	'6': '#ffaa00',
	'7': '#aaaaaa',
	'8': '#555555',
	'9': '#5555ff',
	a: '#55ff55',
	b: '#55ffff',
	c: '#ff5555',
	d: '#ff55ff',
	e: '#ffff55',
	f: '#ffffff',
}

const NAMED_COLORS: Record<string, string> = {
	black: '0',
	dark_blue: '1',
	dark_green: '2',
	dark_aqua: '3',
	dark_red: '4',
	dark_purple: '5',
	gold: '6',
	gray: '7',
	dark_gray: '8',
	blue: '9',
	green: 'a',
	aqua: 'b',
	red: 'c',
	light_purple: 'd',
	yellow: 'e',
	white: 'f',
}

const MAX_LENGTH = 300

function colorOf(value: unknown): string | null {
	if (typeof value !== 'string') return null
	if (/^#[0-9a-fA-F]{6}$/.test(value)) return value.toLowerCase()
	const code = NAMED_COLORS[value]
	return code ? CODE_COLORS[code]! : null
}

/** Splits text with § codes into runs, starting from the given style. */
function fromCodes(text: string, color: string | null, bold: boolean, out: MotdRun[]): void {
	let current = ''
	const flush = () => {
		if (current) out.push({ text: current, color, bold })
		current = ''
	}
	for (let i = 0; i < text.length; i++) {
		const ch = text[i]!
		if (ch === '§' && i + 1 < text.length) {
			const code = text[i + 1]!.toLowerCase()
			flush()
			if (CODE_COLORS[code]) {
				color = CODE_COLORS[code]!
				bold = false
			} else if (code === 'l') bold = true
			else if (code === 'r') {
				color = null
				bold = false
			}
			i++
			continue
		}
		current += ch
	}
	flush()
}

function walk(
	node: unknown,
	color: string | null,
	bold: boolean,
	out: MotdRun[],
	depth: number,
): void {
	if (depth > 20) return
	if (typeof node === 'string') return fromCodes(node, color, bold, out)
	if (Array.isArray(node)) {
		for (const part of node) walk(part, color, bold, out, depth + 1)
		return
	}
	if (!node || typeof node !== 'object') return
	const o = node as Record<string, unknown>
	const ownColor = colorOf(o.color) ?? color
	const ownBold = typeof o.bold === 'boolean' ? o.bold : bold
	if (typeof o.text === 'string') fromCodes(o.text, ownColor, ownBold, out)
	if (Array.isArray(o.extra))
		for (const part of o.extra) walk(part, ownColor, ownBold, out, depth + 1)
}

/** The description as coloured runs, at most a few hundred characters, lines kept. */
export function parseMotd(description: unknown): MotdRun[] {
	const runs: MotdRun[] = []
	walk(description, null, false, runs, 0)
	const out: MotdRun[] = []
	let left = MAX_LENGTH
	for (const run of runs) {
		if (left <= 0) break
		// Keep line breaks, drop other control characters.
		const text = run.text.replace(/[\u0000-\u0009\u000b-\u001f\u007f]/g, '').slice(0, left)
		left -= text.length
		if (text) out.push({ ...run, text })
	}
	return out
}

/** The description as plain text. */
export function motdText(description: unknown): string {
	return parseMotd(description)
		.map((run) => run.text)
		.join('')
		.trim()
}
