// Kestrel website: the newest release, scroll animations and the little interactive bits.

const reduced = matchMedia('(prefers-reduced-motion: reduce)').matches

/* ---------- Newest release (read from the Worker's latest.json) ---------- */

function ago(date) {
	const days = Math.floor((Date.now() - date.getTime()) / 86400000)
	if (days <= 0) return 'today'
	if (days === 1) return 'yesterday'
	if (days < 30) return `${days} days ago`
	const months = Math.floor(days / 30)
	return months === 1 ? 'a month ago' : `${months} months ago`
}

async function loadRelease() {
	try {
		const response = await fetch('/latest.json', { cache: 'no-store' })
		if (!response.ok) return
		const latest = await response.json()
		if (typeof latest.version !== 'string') return
		const version = latest.version.replace(/^v/, '')
		for (const el of document.querySelectorAll('[data-version]')) el.textContent = `v${version}`
		const date = latest.pub_date ? new Date(latest.pub_date) : null
		if (date && !Number.isNaN(date.getTime())) {
			for (const el of document.querySelectorAll('[data-released]')) {
				el.textContent = ago(date)
				el.title = date.toLocaleString()
			}
		}
		for (const el of document.querySelectorAll('[data-release-line]')) el.hidden = false
	} catch {
		// Offline or the Worker is down: the buttons still point at /download/latest.
	}
}

/* ---------- Nav ---------- */

function setupNav() {
	const nav = document.querySelector('.nav')
	const onScroll = () => nav.classList.toggle('scrolled', scrollY > 10)
	onScroll()
	addEventListener('scroll', onScroll, { passive: true })

	const toggle = document.querySelector('.menu-toggle')
	const links = document.querySelector('.nav-links')
	toggle?.addEventListener('click', () => {
		const open = links.classList.toggle('open')
		toggle.setAttribute('aria-expanded', String(open))
	})
	links?.addEventListener('click', (event) => {
		if (event.target.closest('a')) links.classList.remove('open')
	})
}

/* ---------- Hero headline, word by word ---------- */

function splitWords() {
	for (const el of document.querySelectorAll('.words')) {
		let i = 0
		const walk = (node, gradient = false) => {
			for (const child of [...node.childNodes]) {
				if (child.nodeType === Node.TEXT_NODE) {
					const parts = child.textContent.split(/(\s+)/)
					const frag = document.createDocumentFragment()
					for (const part of parts) {
						if (!part) continue
						if (/^\s+$/.test(part)) {
							frag.append(part)
						} else {
							const span = document.createElement('span')
							span.textContent = part
							if (gradient) span.className = 'gradient'
							span.style.animationDelay = `${0.08 + i++ * 0.07}s`
							frag.append(span)
						}
					}
					child.replaceWith(frag)
				} else if (child.nodeType === Node.ELEMENT_NODE) {
					// A gradient over several moving words breaks, so each word gets its own gradient.
					const isGradient = child.classList.contains('gradient')
					if (isGradient) child.classList.remove('gradient')
					walk(child, gradient || isGradient)
				}
			}
		}
		walk(el)
	}
}

/* ---------- Reveal on scroll ---------- */

function setupReveal() {
	const items = document.querySelectorAll('.reveal')
	if (reduced || !('IntersectionObserver' in window)) {
		for (const el of items) el.classList.add('in')
		return
	}
	const observer = new IntersectionObserver(
		(entries) => {
			for (const entry of entries) {
				if (!entry.isIntersecting) continue
				entry.target.classList.add('in')
				observer.unobserve(entry.target)
			}
		},
		{ threshold: 0.15, rootMargin: '0px 0px -40px 0px' },
	)
	for (const el of items) observer.observe(el)
}

/* ---------- Hero window: flattens as you scroll, cycles screenshots ---------- */

function setupShowcase() {
	const win = document.querySelector('.window')
	if (!win) return
	const flatten = () => {
		const rect = win.getBoundingClientRect()
		win.classList.toggle('flat', rect.top < innerHeight * 0.7)
	}
	if (reduced) win.classList.add('flat')
	else {
		flatten()
		addEventListener('scroll', flatten, { passive: true })
	}

	const slides = [...win.querySelectorAll('.slides img')]
	const tabs = document.querySelector('.tabs')
	const buttons = [...tabs.querySelectorAll('button')]
	let index = 0
	let timer = 0
	const show = (next) => {
		index = (next + slides.length) % slides.length
		slides.forEach((img, i) => img.classList.toggle('on', i === index))
		buttons.forEach((b, i) => {
			b.classList.toggle('on', i === index)
			b.setAttribute('aria-selected', String(i === index))
			// restart the progress bar
			const bar = b.querySelector('.bar')
			bar.style.animation = 'none'
			void bar.offsetWidth
			bar.style.animation = ''
		})
		clearTimeout(timer)
		if (!reduced) timer = setTimeout(() => show(index + 1), 5000)
	}
	buttons.forEach((b, i) => b.addEventListener('click', () => show(i)))
	win.addEventListener('mouseenter', () => {
		clearTimeout(timer)
		tabs.classList.add('paused')
	})
	win.addEventListener('mouseleave', () => {
		tabs.classList.remove('paused')
		show(index)
	})
	show(0)
}

/* ---------- Tilt on screenshots, spotlight on cards ---------- */

function setupPointerEffects() {
	if (reduced || matchMedia('(hover: none)').matches) return
	for (const shot of document.querySelectorAll('.shot[data-tilt]')) {
		shot.addEventListener('pointermove', (event) => {
			const r = shot.getBoundingClientRect()
			const x = (event.clientX - r.left) / r.width - 0.5
			const y = (event.clientY - r.top) / r.height - 0.5
			shot.style.transform = `perspective(1000px) rotateY(${x * 8}deg) rotateX(${-y * 8}deg) scale(1.02)`
		})
		shot.addEventListener('pointerleave', () => {
			shot.style.transform = ''
		})
	}
	for (const card of document.querySelectorAll('.card')) {
		card.addEventListener('pointermove', (event) => {
			const r = card.getBoundingClientRect()
			card.style.setProperty('--mx', `${event.clientX - r.left}px`)
			card.style.setProperty('--my', `${event.clientY - r.top}px`)
		})
	}
}

/* ---------- Counting numbers ---------- */

function setupCounters() {
	const counters = document.querySelectorAll('[data-count]')
	const run = (el) => {
		const target = Number(el.dataset.count)
		const suffix = el.dataset.suffix ?? ''
		if (reduced) {
			el.textContent = target + suffix
			return
		}
		const start = performance.now()
		const duration = 1400
		const step = (now) => {
			const t = Math.min(1, (now - start) / duration)
			const eased = 1 - (1 - t) ** 4
			el.textContent = Math.round(target * eased) + suffix
			if (t < 1) requestAnimationFrame(step)
		}
		requestAnimationFrame(step)
	}
	if (!('IntersectionObserver' in window)) {
		counters.forEach(run)
		return
	}
	const observer = new IntersectionObserver(
		(entries) => {
			for (const entry of entries) {
				if (!entry.isIntersecting) continue
				run(entry.target)
				observer.unobserve(entry.target)
			}
		},
		{ threshold: 0.6 },
	)
	counters.forEach((el) => observer.observe(el))
}

/* ---------- Rising pixels in the background ---------- */

function setupPixels() {
	const box = document.querySelector('.pixels')
	if (!box || reduced) return
	const count = innerWidth < 700 ? 10 : 22
	for (let i = 0; i < count; i++) {
		const p = document.createElement('span')
		const size = 4 + Math.random() * 8
		p.style.left = `${Math.random() * 100}%`
		p.style.width = p.style.height = `${size}px`
		p.style.animationDuration = `${14 + Math.random() * 18}s`
		p.style.animationDelay = `${-Math.random() * 30}s`
		box.append(p)
	}
}

/* ---------- Try the launcher's colour themes on this page ---------- */

const THEMES = [
	['Kestrel', '#f07b2a', '#ffb26b', '#1a0f07'],
	['Midnight', '#3fc8c0', '#8ef0e8', '#04201e'],
	['Grove', '#7ccf5b', '#c3f0a8', '#0f1f08'],
	['Amethyst', '#b48cff', '#dcc8ff', '#1a0d33'],
	['Daylight', '#d9621a', '#f59a5a', '#ffffff', true],
	['Ocean', '#38a3ff', '#9fd3ff', '#04182b'],
	['Ember', '#ff5a45', '#ffa497', '#2a0805'],
	['Sakura', '#ff7ab8', '#ffc1de', '#2b0818'],
	['Honey', '#ffb627', '#ffd98a', '#2a1a00'],
	['Slate', '#7c9cff', '#c1cfff', '#0c1430'],
	['Nether', '#e8473b', '#ff8f85', '#ffffff'],
	['Mint', '#119c7a', '#5fe0bf', '#ffffff', true],
	['Lavender', '#7b4fe0', '#b99bff', '#ffffff', true],
	['Contrast', '#ffd400', '#fff08a', '#000000'],
]

function setupThemes() {
	const box = document.querySelector('.swatches')
	const label = document.querySelector('.swatch-name')
	if (!box) return
	const root = document.documentElement.style
	THEMES.forEach(([name, accent, accent2, onAccent, light], i) => {
		const b = document.createElement('button')
		b.className = `swatch${light ? ' light' : ''}${i === 0 ? ' on' : ''}`
		b.style.setProperty('--c', accent)
		b.title = name
		b.setAttribute('aria-label', `Try the ${name} theme on this page`)
		b.addEventListener('click', () => {
			root.setProperty('--accent', accent)
			root.setProperty('--accent-2', accent2)
			root.setProperty('--on-accent', onAccent)
			for (const s of box.children) s.classList.toggle('on', s === b)
			label.textContent = `${name}${light ? ' (a light theme in the launcher)' : ''}`
		})
		box.append(b)
	})
	label.textContent = 'Kestrel'
}

/* ---------- Reviews (loaded from reviews.json, which you fill in yourself) ---------- */

function escapeHtml(text) {
	const div = document.createElement('div')
	div.textContent = text
	return div.innerHTML
}

function stars(rating) {
	const n = Math.max(0, Math.min(5, Math.round(Number(rating) || 0)))
	if (!n) return ''
	return `<div class="stars" aria-label="${n} out of 5">${'★'.repeat(n)}${'☆'.repeat(5 - n)}</div>`
}

async function fetchReviews() {
	// Reviews you add in the admin app live in content.json; reviews.json is a manual fallback.
	try {
		const response = await fetch('/content.json', { cache: 'no-store' })
		if (response.ok) {
			const content = await response.json()
			const list = Array.isArray(content && content.reviews) ? content.reviews : []
			const active = list.filter((r) => r && r.active !== false)
			if (active.length) return active
		}
	} catch {
		// content.json not reachable (e.g. local preview): fall through to reviews.json.
	}
	try {
		const response = await fetch('/reviews.json', { cache: 'no-store' })
		if (response.ok) {
			const list = await response.json()
			if (Array.isArray(list)) return list
		}
	} catch {
		// No reviews file: the section stays hidden.
	}
	return []
}

async function loadReviews() {
	const section = document.getElementById('reviews')
	const grid = document.getElementById('reviews-grid')
	if (!section || !grid) return
	const reviews = await fetchReviews()
	if (!reviews.length) return // stays hidden until you add real ones
	grid.innerHTML = reviews
		.filter((r) => r && typeof r.text === 'string' && r.text.trim())
		.map((r) => {
			const name = r.name ? escapeHtml(String(r.name)) : 'A Kestrel player'
			const role = r.role ? `<span class="role">${escapeHtml(String(r.role))}</span>` : ''
			return `<figure class="review reveal">
				${stars(r.rating)}
				<blockquote>${escapeHtml(String(r.text))}</blockquote>
				<figcaption>${name}${role}</figcaption>
			</figure>`
		})
		.join('')
	if (!grid.children.length) return
	section.hidden = false
	setupReveal()
}

/* ---------- Footer year ---------- */

function setupYear() {
	for (const el of document.querySelectorAll('[data-year]')) el.textContent = new Date().getFullYear()
}

splitWords()
setupNav()
setupReveal()
setupShowcase()
setupPointerEffects()
setupCounters()
setupPixels()
setupThemes()
setupYear()
loadRelease()
loadReviews()
