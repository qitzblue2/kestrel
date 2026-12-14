import { Channel } from '@tauri-apps/api/core'

import { engine } from './api'
import { deserialize } from './generated/postcard/index.js'
import type { AppEvent } from './generated/postcard/index.js'

export type EngineEvent = AppEvent
export type EngineEventTag = EngineEvent['tag']
type EventValue<T extends EngineEventTag> =
	Extract<EngineEvent, { tag: T }> extends {
		value: infer V
	}
		? V
		: never

type Listener<T extends EngineEventTag> = (value: EventValue<T>) => void

const listeners = new Map<EngineEventTag, Set<Listener<EngineEventTag>>>()

/** Subscribes to one kind of engine event; returns a function that unsubscribes. */
export function onEngineEvent<T extends EngineEventTag>(tag: T, listener: Listener<T>): () => void {
	let set = listeners.get(tag)
	if (!set) {
		set = new Set()
		listeners.set(tag, set)
	}
	set.add(listener as unknown as Listener<EngineEventTag>)
	return () => set.delete(listener as unknown as Listener<EngineEventTag>)
}

/** Delivers an event to its listeners; also used by tests. */
export function dispatchEngineEvent(event: EngineEvent): void {
	const set = listeners.get(event.tag)
	if (!set) return
	const value = 'value' in event ? event.value : undefined
	for (const listener of set) {
		try {
			listener(value as never)
		} catch (error) {
			console.error(`Listener for ${event.tag} failed`, error)
		}
	}
}

function decode(message: unknown): EngineEvent | null {
	const bytes =
		message instanceof ArrayBuffer
			? new Uint8Array(message)
			: message instanceof Uint8Array
				? message
				: Array.isArray(message)
					? Uint8Array.from(message as number[])
					: null
	if (!bytes) return null
	try {
		return deserialize('AppEvent', bytes).value as EngineEvent
	} catch (error) {
		console.warn('Could not decode an engine event', error)
		return null
	}
}

let started: Promise<void> | null = null

/** Starts the engine once and connects its event stream. */
export function startEngine(): Promise<void> {
	if (!started) {
		const channel = new Channel<unknown>()
		channel.onmessage = (message) => {
			const event = decode(message)
			if (event) dispatchEngineEvent(event)
		}
		started = engine.start(channel)
	}
	return started
}
