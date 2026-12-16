<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { api } from '../lib/api'
import type { StatusPage } from '../lib/types'
import { overallText, percent, timeAgo } from '../lib/format'
import UptimeBars from '../components/UptimeBars.vue'
import StateBadge from '../components/StateBadge.vue'
import IncidentList from '../components/IncidentList.vue'

/** How often the page fetches fresh data while it is open. */
const REFRESH_MS = 30_000

const page = ref<StatusPage | null>(null)
const error = ref<string | null>(null)
const loading = ref(true)
let timer: number | undefined

async function load() {
  try {
    page.value = await api.status()
    document.title = page.value.title
    error.value = null
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load()
  timer = window.setInterval(load, REFRESH_MS)
})
onUnmounted(() => window.clearInterval(timer))
</script>

<template>
  <main class="container">
    <div v-if="loading && !page" class="loading" aria-busy="true" aria-label="Loading the status">
      <div class="skeleton" style="height: 2.2rem; width: 45%" />
      <div class="skeleton" style="height: 3.2rem" />
      <div class="skeleton" style="height: 14rem" />
    </div>

    <div v-else-if="!page" class="banner bad" role="alert">
      <span>Couldn't load the status: {{ error }}</span>
      <button class="spacer" @click="load">Try again</button>
    </div>

    <template v-else>
      <header class="page-header">
        <h1>{{ page.title }}</h1>
        <p class="muted small updated">Updated {{ timeAgo(page.generatedAt) }}</p>
      </header>

      <p class="banner" :class="page.overall.toLowerCase()" role="status">{{ overallText[page.overall] }}</p>
      <p v-if="error" class="muted small stale" role="alert">
        Couldn't refresh ({{ error }}). Showing what was loaded {{ timeAgo(page.generatedAt) }}.
      </p>

      <section class="card monitors" aria-label="Services">
        <p v-if="page.monitors.length === 0" class="empty muted">
          Nothing is being monitored yet. Add a monitor on the <RouterLink to="/admin">admin page</RouterLink>.
        </p>
        <article v-for="m in page.monitors" :key="m.slug" class="monitor">
          <div class="row">
            <RouterLink :to="`/m/${m.slug}`" class="name">{{ m.name }}</RouterLink>
            <StateBadge :state="m.state" />
          </div>
          <UptimeBars
            :days="m.days"
            :caption="`${percent(m.uptime90d)} uptime`"
            :narrow-caption="`${percent(m.uptime30d)} uptime`"
          />
        </article>
      </section>

      <section>
        <h2>Recent incidents</h2>
        <IncidentList :incidents="page.incidents" show-monitor />
      </section>
    </template>
  </main>
</template>

<style scoped>
.loading { display: grid; gap: 1.5rem; }
.updated { margin: 0; }
.stale { margin: -0.75rem 0 0; }
.monitors { display: grid; gap: 1.5rem; }
.monitor { display: grid; gap: 0.5rem; }
.monitor + .monitor { border-top: 1px solid var(--border); padding-top: 1.5rem; }
.row { display: flex; justify-content: space-between; align-items: center; gap: 0.75rem; }
.name { font-weight: 600; color: var(--text); text-decoration: none; }
.name:hover { text-decoration: underline; }
.empty { margin: 0; }
</style>
