import DOMPurify from 'dompurify'
import { marked } from 'marked'

/**
 * Turns a project description into safe HTML. Scripts, frames, forms and inline handlers are
 * removed; only web images and links are kept.
 */
export function renderMarkdown(source: string): string {
	const html = marked.parse(source, { gfm: true, breaks: false, async: false }) as string
	return DOMPurify.sanitize(html, {
		FORBID_TAGS: [
			'style',
			'iframe',
			'form',
			'input',
			'button',
			'object',
			'embed',
			'video',
			'audio',
		],
		FORBID_ATTR: ['style'],
		ALLOWED_URI_REGEXP: /^(https?:|mailto:|#)/i,
	})
}
