<script setup lang="ts">
import { openUrl } from '@tauri-apps/plugin-opener'
import {
	Check,
	BookOpen,
	Bug,
	Code,
	Download,
	ExternalLink,
	Heart,
	Image,
	Layers,
	MessageCircle,
	Plus,
} from 'lucide-vue-next'
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

import { instances, modrinth } from '@/engine/api'
import type { Project, ProjectVersion, TeamMember } from '@/engine/types'
import { formatCount, formatDate, loaderName } from '@/lib/format'
import { installInto, installModpack } from '@/lib/install'
import { renderMarkdown } from '@/lib/markdown'
import { findInstance } from '@/stores/library'
import { showError } from '@/stores/toasts'
import { openInstall, type InstallRequest } from '@/stores/ui'
import { KButton, KChip, KEmpty, KSpinner, KTabs } from '@/ui'

const props = defineProps<{ id: string }>()
const route = useRoute()
const project = ref<Project | null>(null)
const versionList = ref<ProjectVersion[]>([])
const team = ref<TeamMember[]>([])
const loading = ref(true)
const tab = ref<'about' | 'versions' | 'gallery'>('about')
const instance = computed(() =>
	typeof route.query.instance === 'string' ? findInstance(route.query.instance) : undefined,
)

watch(
	() => props.id,
	async (id) => {
		loading.value = true
		tab.value = 'about'
		try {
			project.value = await modrinth.project(id)
			if (project.value) {
				const [list, members] = await Promise.all([
					modrinth.versions(project.value.id),
					modrinth.team(project.value.team).catch(() => null),
				])
				versionList.value = (list ?? []).sort((a, b) =>
					b.date_published.localeCompare(a.date_published),
				)
				team.value = members ?? []
			}
		} catch (error) {
			showError(error, 'Could not load this project')
		} finally {
			loading.value = false
		}
	},
	{ immediate: true },
)

const body = computed(() => (project.value ? renderMarkdown(project.value.body) : ''))
const shownVersions = computed(() =>
	instance.value
		? versionList.value.filter(
				(v) =>
					v.game_versions.includes(instance.value!.game_version) &&
					(project.value?.project_type !== 'mod' || v.loaders.includes(instance.value!.loader)),
			)
		: versionList.value,
)

function onBodyClick(event: MouseEvent): void {
	const link = (event.target as HTMLElement).closest('a')
	if (!link) return
	event.preventDefault()
	const href = link.getAttribute('href') ?? ''
	if (/^https?:/i.test(href)) void openUrl(href)
}

function request(versionId: string | null): InstallRequest {
	const p = project.value!
	const version = versionId ? versionList.value.find((v) => v.id === versionId) : undefined
	return {
		projectId: p.id,
		title: p.title,
		iconUrl: p.icon_url,
		projectType: p.project_type,
		versionId,
		gameVersions: version?.game_versions ?? p.game_versions,
		loaders: (version?.loaders ?? p.loaders).filter((l) =>
			['fabric', 'forge', 'quilt', 'neoforge'].includes(l),
		),
	}
}

// Whether the project is already in the instance the page was opened for.
const alreadyInstalled = ref(false)
watch(
	() => [instance.value?.id, project.value?.id],
	async () => {
		alreadyInstalled.value = false
		const target = instance.value
		const id = project.value?.id
		if (!target || !id) return
		const ids = await instances.installedProjectIds(target.id).catch((): string[] => [])
		alreadyInstalled.value = ids.includes(id)
	},
	{ immediate: true },
)

const busy = ref<string | null>(null)
async function install(versionId: string | null): Promise<void> {
	if (!project.value) return
	const key = versionId ?? 'latest'
	busy.value = key
	if (project.value.project_type === 'modpack') await installModpack(request(versionId))
	else if (instance.value) {
		if (await installInto(request(versionId), instance.value)) alreadyInstalled.value = true
	} else openInstall(request(versionId))
	busy.value = null
}

const links = computed(() => {
	const p = project.value
	if (!p) return []
	return [
		{
			label: 'Website',
			url: `https://modrinth.com/${p.project_type}/${p.slug ?? p.id}`,
			icon: ExternalLink,
		},
		{ label: 'Source', url: p.source_url, icon: Code },
		{ label: 'Issues', url: p.issues_url, icon: Bug },
		{ label: 'Wiki', url: p.wiki_url, icon: BookOpen },
		{ label: 'Discord', url: p.discord_url, icon: MessageCircle },
	].filter((link): link is { label: string; url: string; icon: typeof Code } => Boolean(link.url))
})
</script>

<template>
	<div class="k-page">
		<div v-if="loading" class="k-row" style="justify-content: center; padding: 64px">
			<KSpinner />
		</div>
		<KEmpty v-else-if="!project" title="Project not found" />
		<template v-else>
			<header class="project-head">
				<img v-if="project.icon_url" :src="project.icon_url" alt="" class="project-head__icon" />
				<div class="k-grow k-stack" style="gap: 6px; min-width: 0">
					<h1>{{ project.title }}</h1>
					<p class="k-muted" style="margin: 0">{{ project.description }}</p>
					<div class="k-row k-wrap k-small k-muted" style="gap: 14px">
						<span><Download class="icon" /> {{ formatCount(project.downloads) }} downloads</span>
						<span><Heart class="icon" /> {{ formatCount(project.followers) }}</span>
						<span v-if="team.length"
							>by
							{{
								team
									.filter((m) => m.is_owner)
									.map((m) => m.user.username)
									.join(', ') || team[0]!.user.username
							}}</span
						>
						<span>Updated {{ formatDate(project.updated) }}</span>
					</div>
					<div class="k-row k-wrap" style="gap: 6px">
						<KChip v-for="loader in project.loaders" :key="loader" tone="accent">{{
							loaderName(loader)
						}}</KChip>
						<KChip
							v-for="category in project.categories.filter((c) => !project!.loaders.includes(c))"
							:key="category"
							>{{ category }}</KChip
						>
					</div>
				</div>
				<div class="k-stack" style="align-items: flex-end">
					<KButton
						v-if="alreadyInstalled && instance && project.project_type !== 'modpack'"
						size="lg"
						disabled
						><Check /> Installed in {{ instance.name }}</KButton
					>
					<KButton
						v-else
						variant="primary"
						size="lg"
						:loading="busy === 'latest'"
						@click="install(null)"
					>
						<Download v-if="project.project_type === 'modpack'" /><Plus v-else />
						{{
							project.project_type === 'modpack'
								? 'Install'
								: instance
									? `Add to ${instance.name}`
									: 'Add to an instance'
						}}
					</KButton>
					<div class="k-row" style="gap: 4px">
						<KButton
							v-for="link in links"
							:key="link.label"
							size="sm"
							variant="ghost"
							icon-only
							:label="link.label"
							@click="openUrl(link.url)"
						>
							<component :is="link.icon" />
						</KButton>
					</div>
				</div>
			</header>
			<KTabs
				v-model="tab"
				label="Project sections"
				:tabs="[
					{ id: 'about', label: 'About', icon: BookOpen },
					{ id: 'versions', label: 'Versions', icon: Layers, count: versionList.length },
					...(project.gallery.length
						? [
								{
									id: 'gallery' as const,
									label: 'Gallery',
									icon: Image,
									count: project.gallery.length,
								},
							]
						: []),
				]"
			/>
			<!-- eslint-disable vue/no-v-html -- the HTML is sanitised by renderMarkdown -->
			<article
				v-if="tab === 'about'"
				class="markdown k-card k-selectable"
				@click="onBodyClick"
				v-html="body"
			/>
			<!-- eslint-enable vue/no-v-html -->
			<section v-else-if="tab === 'versions'" class="k-stack" style="gap: 6px">
				<p v-if="instance" class="k-muted k-small">Showing versions for {{ instance.name }}.</p>
				<div v-for="version in shownVersions.slice(0, 100)" :key="version.id" class="version">
					<div class="k-grow" style="min-width: 0">
						<div class="k-row" style="gap: 8px">
							<span style="font-weight: 700" class="k-truncate">{{
								version.name || version.version_number
							}}</span>
							<KChip
								:tone="
									version.version_type === 'release'
										? 'success'
										: version.version_type === 'beta'
											? 'warning'
											: 'danger'
								"
								>{{ version.version_type }}</KChip
							>
						</div>
						<div class="k-faint k-small k-truncate">
							{{ version.loaders.map(loaderName).join(', ') }} ·
							{{ version.game_versions.slice(-4).join(', ') }} ·
							{{ formatDate(version.date_published) }} ·
							{{ formatCount(version.downloads) }} downloads
						</div>
					</div>
					<KButton size="sm" :loading="busy === version.id" @click="install(version.id)">
						{{ project.project_type === 'modpack' ? 'Install' : 'Add' }}
					</KButton>
				</div>
				<KEmpty v-if="shownVersions.length === 0" title="No versions fit" />
			</section>
			<section v-else class="gallery">
				<figure v-for="image in project.gallery" :key="image.url" class="k-card">
					<img :src="image.url" :alt="image.title ?? ''" loading="lazy" />
					<figcaption v-if="image.title" class="k-muted k-small">{{ image.title }}</figcaption>
				</figure>
			</section>
		</template>
	</div>
</template>

<style scoped>
.project-head {
	display: flex;
	gap: calc(var(--k-gap) * 1.5);
	align-items: flex-start;
}
.project-head__icon {
	width: 104px;
	height: 104px;
	border-radius: var(--k-radius);
	object-fit: cover;
	flex-shrink: 0;
}
.icon {
	width: 13px;
	height: 13px;
	vertical-align: -2px;
}
.version {
	display: flex;
	align-items: center;
	gap: 12px;
	padding: 10px 14px;
	border-radius: var(--k-radius-sm);
	background: var(--k-card);
	border: 1px solid var(--k-border);
}
.gallery {
	display: grid;
	grid-template-columns: repeat(auto-fill, minmax(320px, 1fr));
	gap: var(--k-gap);
}
.gallery figure {
	margin: 0;
	padding: 8px;
}
.gallery img {
	width: 100%;
	border-radius: var(--k-radius-sm);
}
.markdown {
	line-height: 1.65;
	overflow-wrap: anywhere;
}
.markdown :deep(img) {
	max-width: 100%;
	height: auto;
	border-radius: var(--k-radius-sm);
}
.markdown :deep(a) {
	color: var(--k-accent);
}
.markdown :deep(pre),
.markdown :deep(code) {
	background: var(--k-raised);
	border-radius: var(--k-radius-xs);
	padding: 2px 5px;
	font-size: 0.9em;
}
.markdown :deep(pre) {
	padding: 12px;
	overflow-x: auto;
}
.markdown :deep(table) {
	border-collapse: collapse;
}
.markdown :deep(td),
.markdown :deep(th) {
	border: 1px solid var(--k-border);
	padding: 4px 8px;
}
.markdown :deep(h1),
.markdown :deep(h2),
.markdown :deep(h3) {
	margin-top: 1.2em;
}
</style>
