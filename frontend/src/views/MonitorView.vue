<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import { ApiError, api } from '../lib/api'
import type { MonitorDetail } from '../lib/types'
import { dateTime, percent, timeAgo } from '../lib/format'
import UptimeBars from '../components/UptimeBars.vue'
import StateBadge from '../components/StateBadge.vue'
import LatencyChart from '../components/LatencyChart.vue'
import IncidentList from '../components/IncidentList.vue'

const REFRESH_MS = 30_000
const LATEST_CHECKS = 10

const props = defineProps<{ slug: string }>()
const detail = ref<MonitorDetail | null>(null)
const error = ref<string | null>(null)
const notFound = ref(false)
const loading = ref(true)

async function load() {
  try {
    detail.value = await api.monitorDetail(props.slug)
    document.title = detail.value.monitor.name
    error.value = null
    notFound.value = false
  } catch (e) {
    notFound.value = e instanceof ApiError && e.status === 404
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

watch(
  () => props.slug,
  () => {
    detail.value = null
    loading.value = true
    load()
  },
  { immediate: true },
)
const timer = window.setInterval(load, REFRESH_MS)
onUnmounted(() => window.clearInterval(timer))

const latest = computed(() => (detail.value ? [...detail.value.recent].reverse().slice(0, LATEST_CHECKS) : []))
</script>

<template>
  <main class="container">
    <RouterLink to="/" class="back">← All services</RouterLink>

    <div v-if="loading && !detail" class="loading" aria-busy="true" aria-label="Loading">
      <div class="skeleton" style="height: 2.2rem; width: 40%" />
      <div class="skeleton" style="height: 5rem" />
      <div class="skeleton" style="height: 10rem" />
    </div>

    <div v-else-if="notFound" class="card empty">
      <h1>Not found</h1>
      <p class="muted">There is no public service called “{{ slug }}”.</p>
    </div>

    <div v-else-if="!detail" class="banner bad" role="alert">
      <span>Couldn't load this service: {{ error }}</span>
      <button class="spacer" @click="load">Try again</button>
    </div>

    <template v-else>
      <header class="page-header">
        <h1>{{ detail.monitor.name }}</h1>
        <StateBadge :state="detail.monitor.state" />
      </header>
      <p class="muted subtitle">Last checked {{ timeAgo(detail.monitor.lastCheckedAt) }}</p>

      <section class="stats" aria-label="Uptime">
        <div class="card"><span class="muted">Last 24 hours</span><strong>{{ percent(detail.monitor.uptime24h) }}</strong></div>
        <div class="card"><span class="muted">Last 30 days</span><strong>{{ percent(detail.monitor.uptime30d) }}</strong></div>
        <div class="card"><span class="muted">Last 90 days</span><strong>{{ percent(detail.monitor.uptime90d) }}</strong></div>
        <div class="card">
          <span class="muted">Avg response, 24h</span>
          <strong>{{ detail.monitor.avgLatencyMs24h == null ? '–' : `${detail.monitor.avgLatencyMs24h} ms` }}</strong>
        </div>
      </section>

      <section class="card">
        <h2>Response time</h2>
        <LatencyChart v-if="detail.recent.length" :checks="detail.recent" />
        <p v-else class="muted empty">No checks yet.</p>
      </section>

      <section class="card">
        <h2>Uptime</h2>
        <UptimeBars
          :days="detail.monitor.days"
          :caption="`${percent(detail.monitor.uptime90d)} uptime`"
          :narrow-caption="`${percent(detail.monitor.uptime30d)} uptime`"
        />
      </section>

      <section>
        <h2>Incidents</h2>
        <IncidentList :incidents="detail.incidents" />
      </section>

      <section v-if="latest.length" class="card">
        <h2>Latest checks</h2>
        <ul class="checks">
          <li v-for="(c, i) in latest" :key="`${c.at}-${i}`">
            <span class="result" :class="c.up ? 'good' : 'bad'">{{ c.up ? 'Up' : 'Down' }}</span>
            <time :datetime="c.at">{{ dateTime(c.at) }}</time>
            <span class="latency">{{ c.latencyMs == null ? '' : `${c.latencyMs} ms` }}</span>
            <span class="message muted">{{ c.message }}</span>
          </li>
        </ul>
      </section>
    </template>
  </main>
</template>

<style scoped>
.back { color: var(--muted); text-decoration: none; font-size: 0.9rem; width: fit-content; }
.back:hover { color: var(--text); }
.loading { display: grid; gap: 1.5rem; }
.empty { margin: 0; }
.empty h1 { margin-bottom: 0.5rem; }
.subtitle { margin: -1rem 0 0; }
.stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 0.75rem; }
.stats .card { display: grid; gap: 0.25rem; }
.stats .muted { font-size: 0.85rem; }
.stats strong { font-size: 1.5rem; font-variant-numeric: tabular-nums; }
@media (max-width: 560px) {
  .stats { grid-template-columns: 1fr 1fr; }
  .stats strong { font-size: 1.25rem; }
}
.checks { list-style: none; margin: 0; padding: 0; font-size: 0.9rem; }
.checks li {
  display: grid; grid-template-columns: 3.5rem 11rem 4.5rem 1fr; gap: 0.25rem 0.75rem; align-items: baseline;
  padding: 0.5rem 0; border-bottom: 1px solid var(--border);
}
.checks li:last-child { border-bottom: none; }
.result { font-weight: 600; }
.result.good { color: var(--good); }
.result.bad { color: var(--bad); }
.latency { font-variant-numeric: tabular-nums; text-align: right; }
.message { overflow-wrap: anywhere; }
@media (max-width: 560px) {
  .checks li { grid-template-columns: 3rem 1fr auto; }
  .message { grid-column: 2 / -1; font-size: 0.8rem; }
}
</style>
