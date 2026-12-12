<script setup lang="ts">
import { ref, watchEffect } from 'vue'
import { api } from '../lib/api'
import type { MonitorDetail } from '../lib/types'
import { dateTime, percent, timeAgo } from '../lib/format'
import UptimeBars from '../components/UptimeBars.vue'
import StateBadge from '../components/StateBadge.vue'
import LatencyChart from '../components/LatencyChart.vue'
import IncidentList from '../components/IncidentList.vue'

const props = defineProps<{ slug: string }>()
const detail = ref<MonitorDetail | null>(null)
const error = ref<string | null>(null)

watchEffect(async () => {
  try {
    detail.value = await api.monitorDetail(props.slug)
    error.value = null
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  }
})
</script>

<template>
  <main class="container">
    <RouterLink to="/" class="back">← All systems</RouterLink>
    <p v-if="error" class="banner bad">{{ error }}</p>
    <template v-if="detail">
      <header class="page-header">
        <h1>{{ detail.monitor.name }}</h1>
        <StateBadge :state="detail.monitor.state" />
      </header>
      <p class="muted">Last checked {{ timeAgo(detail.monitor.lastCheckedAt) }}</p>

      <section class="stats">
        <div class="card"><span class="muted">Last 24 hours</span><strong>{{ percent(detail.monitor.uptime24h) }}</strong></div>
        <div class="card"><span class="muted">Last 30 days</span><strong>{{ percent(detail.monitor.uptime30d) }}</strong></div>
        <div class="card"><span class="muted">Last 90 days</span><strong>{{ percent(detail.monitor.uptime90d) }}</strong></div>
        <div class="card">
          <span class="muted">Avg response</span>
          <strong>{{ detail.monitor.avgLatencyMs24h == null ? '–' : `${detail.monitor.avgLatencyMs24h} ms` }}</strong>
        </div>
      </section>

      <section class="card">
        <h2>Response time</h2>
        <LatencyChart v-if="detail.recent.length" :checks="detail.recent" />
        <p v-else class="muted">No checks yet.</p>
      </section>

      <section class="card">
        <h2>Last 90 days</h2>
        <UptimeBars :days="detail.monitor.days" />
      </section>

      <section>
        <h2>Incidents</h2>
        <IncidentList :incidents="detail.incidents" />
      </section>

      <section v-if="detail.recent.length" class="card">
        <h2>Latest checks</h2>
        <table>
          <tbody>
            <tr v-for="c in [...detail.recent].reverse().slice(0, 10)" :key="c.at">
              <td><time :datetime="c.at">{{ dateTime(c.at) }}</time></td>
              <td :class="c.up ? 'good' : 'bad'">{{ c.up ? 'Up' : 'Down' }}</td>
              <td>{{ c.latencyMs == null ? '' : `${c.latencyMs} ms` }}</td>
              <td class="muted">{{ c.message }}</td>
            </tr>
          </tbody>
        </table>
      </section>
    </template>
  </main>
</template>

<style scoped>
.back { color: var(--muted); text-decoration: none; font-size: 0.9rem; }
.stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(140px, 1fr)); gap: 0.75rem; }
.stats .card { display: grid; gap: 0.25rem; }
.stats strong { font-size: 1.5rem; }
td.good { color: var(--good); }
td.bad { color: var(--bad); }
</style>
