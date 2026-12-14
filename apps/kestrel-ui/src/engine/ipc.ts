import { invoke } from '@tauri-apps/api/core'

/** An error returned by the engine, with the message it gave. */
export class EngineError extends Error {
	constructor(
		message: string,
		readonly command: string,
		readonly raw: unknown,
	) {
		super(message)
		this.name = 'EngineError'
	}
}

/** Turns anything the engine or the browser threw into a readable sentence. */
export function errorMessage(error: unknown): string {
	if (error == null) return 'Something went wrong.'
	if (typeof error === 'string') return error
	if (error instanceof Error) return error.message || 'Something went wrong.'
	if (typeof error === 'object') {
		const record = error as Record<string, unknown>
		for (const key of ['message', 'error', 'description']) {
			const value = record[key]
			if (typeof value === 'string' && value) return value
		}
	}
	return String(error)
}

/**
 * The engine prefixes errors with their kind, such as "invalid input: ". People only need the
 * sentence after it.
 */
export function cleanEngineMessage(message: string): string {
	return message.replace(/^[a-z][a-z ]{2,40}: (?=[A-Z0-9"'])/, '').trim()
}

/** Calls an engine command, as `plugin:name|command` or a bare app command. */
export async function call<T>(command: string, args: Record<string, unknown> = {}): Promise<T> {
	try {
		return await invoke<T>(command, args)
	} catch (error) {
		throw new EngineError(cleanEngineMessage(errorMessage(error)), command, error)
	}
}

/** Builds a caller for one engine plugin, so `instance('list')` calls `plugin:instance|instance_list`. */
export function plugin(name: string, prefix = '') {
	return <T>(command: string, args: Record<string, unknown> = {}) =>
		call<T>(`plugin:${name}|${prefix}${command}`, args)
}
