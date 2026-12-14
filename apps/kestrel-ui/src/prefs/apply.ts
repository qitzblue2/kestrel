import type { Theme } from './model'

const SPACING: Record<Theme['density'], number> = { compact: 0.8, cozy: 1, roomy: 1.2 }

function kebab(name: string): string {
	return name.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)
}

/** CSS custom properties for a theme; every style in the interface reads these. */
export function themeVariables(theme: Theme): Record<string, string> {
	const vars: Record<string, string> = {}
	for (const [key, value] of Object.entries(theme.colors)) vars[`--k-${kebab(key)}`] = value
	vars['--k-radius'] = `${theme.radius}px`
	vars['--k-radius-sm'] = `${Math.round(theme.radius * 0.6)}px`
	vars['--k-radius-xs'] = `${Math.round(theme.radius * 0.4)}px`
	vars['--k-font'] = theme.font
	vars['--k-font-size'] = `${theme.fontSize}px`
	vars['--k-space'] = `${SPACING[theme.density]}`
	vars['--k-glass'] = `${theme.glass}`
	vars['--k-bg-blur'] = `${theme.background.blur}px`
	vars['--k-bg-dim'] = `${theme.background.dim}`
	return vars
}

/** Applies a theme to the document. */
export function applyTheme(theme: Theme, root: HTMLElement = document.documentElement): void {
	for (const [name, value] of Object.entries(themeVariables(theme))) {
		root.style.setProperty(name, value)
	}
	root.dataset.mode = theme.mode
	root.style.colorScheme = theme.mode
	root.dataset.hasBackground = theme.background.image ? 'true' : 'false'
	root.style.setProperty(
		'--k-bg-image',
		theme.background.image ? `url(${JSON.stringify(theme.background.image)})` : 'none',
	)
}

const CUSTOM_CSS_ID = 'kestrel-custom-css'

/** Adds the user's own CSS last, so it wins over the built-in styles. */
export function applyCustomCss(css: string, enabled: boolean): void {
	let style = document.getElementById(CUSTOM_CSS_ID) as HTMLStyleElement | null
	if (!enabled || !css.trim()) {
		style?.remove()
		return
	}
	if (!style) {
		style = document.createElement('style')
		style.id = CUSTOM_CSS_ID
	}
	// Re-append so it stays after any styles added later.
	document.head.appendChild(style)
	if (style.textContent !== css) style.textContent = css
}

export function setAnimations(enabled: boolean): void {
	document.documentElement.dataset.animations = enabled ? 'on' : 'off'
}
