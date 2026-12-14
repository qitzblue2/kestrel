<script setup lang="ts">
import { Puzzle } from 'lucide-vue-next'

import { enabledPlugins, installedPlugins } from '@/plugins/registry'
import { KButton } from '@/ui'
</script>

<template>
	<section class="k-stack">
		<div class="k-card k-stack">
			<p style="margin: 0">
				{{ installedPlugins.length }} plugins installed, {{ enabledPlugins.length }} turned on.
			</p>
			<div>
				<KButton variant="primary" to="/plugins"><Puzzle /> Manage plugins</KButton>
			</div>
		</div>
		<div class="k-card k-stack docs">
			<h3>Making a plugin</h3>
			<p class="k-muted">
				Make a folder in the plugins folder. Its name is the plugin's id: lowercase letters, digits,
				<code>-</code> and <code>_</code>. Put a <code>manifest.json</code> in it:
			</p>
			<pre class="k-selectable">
{
  "name": "Sunset",
  "version": "1.0.0",
  "author": "you",
  "description": "A warm theme and a play-time page.",
  "themes": [
    { "id": "sunset", "name": "Sunset", "mode": "dark",
      "colors": { "background": "#1d1420", "accent": "#ff8a5c" } }
  ],
  "css": "style.css",
  "pages": [{ "id": "stats", "label": "Sunset stats", "entry": "page.html" }],
  "permissions": ["instances:read", "notify"]
}</pre>
			<p class="k-muted">
				Every part is optional except <code>name</code>. Themes only need the colours you want to
				change. A page runs in a sandboxed frame and talks to the launcher with messages:
			</p>
			<pre class="k-selectable">
let next = 1
function ask(method, params) {
  const id = next++
  parent.postMessage({ kestrel: 1, id, method, params }, '*')
  return new Promise((resolve, reject) =>
    addEventListener('message', function on(e) {
      if (e.data?.kestrel !== 1 || e.data.id !== id) return
      removeEventListener('message', on)
      'error' in e.data ? reject(e.data.error) : resolve(e.data.result)
    }))
}
const instances = await ask('instances.list')
await ask('notify', { title: 'Hello', text: instances.length + ' instances' })</pre>
			<p class="k-muted">
				Methods: <code>theme.get</code>, <code>instances.list</code> (needs
				<code>instances:read</code>), <code>instances.launch</code> and
				<code>instances.stop</code> with <code>{ id }</code> (need <code>instances:launch</code>),
				<code>notify</code> with <code>{ title, text }</code> (needs <code>notify</code>) and
				<code>navigate</code> with <code>{ path }</code> (needs <code>navigate</code>). The page
				also receives <code>{ kestrel: 1, event: 'theme', data }</code> whenever the theme changes.
			</p>
		</div>
	</section>
</template>

<style scoped>
.docs pre {
	margin: 0;
	padding: 12px;
	border-radius: var(--k-radius-sm);
	background: var(--k-raised);
	overflow-x: auto;
	font-size: 0.85em;
}
.docs p {
	margin: 0;
}
code {
	padding: 1px 5px;
	border-radius: var(--k-radius-xs);
	background: var(--k-raised);
	font-size: 0.9em;
}
</style>
