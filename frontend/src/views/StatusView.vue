<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { api } from '../lib/api'
import type { StatusPage } from '../lib/types'
import { overallText, percent, timeAgo } from '../lib/format'
import UptimeBars from '../components/UptimeBars.vue'
import StateBadge from '../components/StateBadge.vue'
import IncidentList from '../components/IncidentList.vue'

const page = ref<StatusPage | null>(null)
const error = ref<string | null>(null)
let timer: number | undefined

async function load() {
  try {
    page.value = await api.status()
    document.title = page.value.title
    error.value = null
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  }
}

onMounted(() => {
  load()
  timer = window.setInterval(load, 30_000)
})
onUnmounted(() => window.clearInterval(timer))
</script>

<template>
  <main class="container">
    <p v-if="error && !page" class="banner bad">Couldn't load the status: {{ error }}</p>
    <template v-if="page">
      <header class="page-header">
        <h1>{{ page.title }}</h1>
        <p class="muted">Updated {{ timeAgo(page.generatedAt) }}</p>
      </header>

      <p class="banner" :class="page.overall.toLowerCase()">{{ overallText[page.overall] }}</p>

      <section class="card monitors">
        <p v-if="page.monitors.length === 0" class="muted">No monitors yet. Add one on the admin page.</p>
        <article v-for="m in page.monitors" :key="m.slug" class="monitor">
          <div class="row">
            <RouterLink :to="`/m/${m.slug}`" class="name">{{ m.name }}</RouterLink>
            <StateBadge :state="m.state" />
          </div>
          <UptimeBars :days="m.days" />
          <div class="row muted small">
            <span>90 days ago</span>
            <span>{{ percent(m.uptime90d) }} uptime</span>
            <span>Today</span>
          </div>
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
.monitors { display: grid; gap: 1.75rem; }
.monitor { display: grid; gap: 0.5rem; }
.row { display: flex; justify-content: space-between; align-items: center; gap: 1rem; }
.name { font-weight: 600; color: var(--text); text-decoration: none; }
.name:hover { text-decoration: underline; }
.small { font-size: 0.8rem; }
</style>
