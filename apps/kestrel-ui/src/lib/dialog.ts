import { invoke } from '@tauri-apps/api/core'

export interface ConfirmOptions {
	title?: string
	kind?: 'info' | 'warning' | 'error'
	okLabel?: string
	cancelLabel?: string
}

/**
 * Ask the user to confirm something; resolves true if they accept.
 *
 * This calls the dialog plugin's native `confirm` command directly instead of using the bundled
 * JS plugin's confirm(). The JS plugin (2.9.0) targets a newer native plugin than the one built
 * in (2.4.0): it sends the button labels in a shape the native side can't parse, so its confirm()
 * always throws and the caller's action silently never runs. Talking to the native command the
 * way 2.4.0 expects keeps our custom button labels and returns a plain boolean.
 */
export async function confirm(message: string, options: ConfirmOptions = {}): Promise<boolean> {
	return invoke<boolean>('plugin:dialog|confirm', {
		message,
		title: options.title,
		kind: options.kind,
		okButtonLabel: options.okLabel,
		cancelButtonLabel: options.cancelLabel,
	})
}
