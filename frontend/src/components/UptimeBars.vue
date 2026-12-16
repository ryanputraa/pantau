<script setup lang="ts">
import { computed, ref } from 'vue'
import type { DayBar } from '../lib/types'
import { barTone, dateLabel, percent } from '../lib/format'

/** `caption` sits in the scale line; `narrowCaption` replaces it on narrow screens, which show fewer days. */
const props = defineProps<{ days: DayBar[]; caption?: string; narrowCaption?: string }>()

/** Narrow screens show only this many of the most recent days, so each bar stays wide enough to see and tap. */
const NARROW_DAYS = 30

const active = ref<DayBar | null>(null)

function describe(day: DayBar): string {
  const parts = [dateLabel(day.date)]
  parts.push(day.checks ? `${percent(day.uptime)} up (${day.checks} checks)` : 'no data')
  if (day.incidents) parts.push(day.incidents === 1 ? '1 incident' : `${day.incidents} incidents`)
  return parts.join(' · ')
}

/** One sentence for screen readers instead of 90 separate bars. */
const summary = computed(() => {
  let checks = 0
  let up = 0
  let incidentDays = 0
  for (const d of props.days) {
    checks += d.checks
    up += (d.uptime ?? 0) * d.checks
    if (d.incidents) incidentDays++
  }
  const uptime = checks ? `${percent(up / checks)} uptime` : 'no data yet'
  const incidents = incidentDays === 1 ? '1 day with incidents' : `${incidentDays} days with incidents`
  return `Last ${props.days.length} days: ${uptime}, ${incidents}.`
})
</script>

<template>
  <div class="uptime">
    <div class="bars" role="img" :aria-label="summary" @mouseleave="active = null">
      <span
        v-for="(day, i) in days"
        :key="day.date"
        class="bar"
        :class="[barTone(day.uptime), { older: i < days.length - NARROW_DAYS, active: active === day }]"
        :title="describe(day)"
        @mouseenter="active = day"
        @touchstart.passive="active = day"
      />
    </div>
    <div class="scale muted" aria-hidden="true">
      <span><span class="wide-only">{{ days.length }} days ago</span><span class="narrow-only">{{ NARROW_DAYS }} days ago</span></span>
      <span class="rule" />
      <span v-if="active" class="detail">{{ describe(active) }}</span>
      <span v-else class="detail">
        <span :class="{ 'wide-only': narrowCaption }">{{ caption }}</span>
        <span v-if="narrowCaption" class="narrow-only">{{ narrowCaption }}</span>
      </span>
      <span class="rule" />
      <span>Today</span>
    </div>
  </div>
</template>

<style scoped>
.uptime { display: grid; gap: 0.25rem; }
.bars {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: 1fr;
  gap: 2px;
  height: 34px;
}
.bar { border-radius: 2px; background: var(--none); transition: opacity 0.1s; }
.bar.good { background: var(--bar-good); }
.bar.warn { background: var(--bar-warn); }
.bar.bad { background: var(--bar-bad); }
.bars:hover .bar:not(.active) { opacity: 0.55; }
.scale { display: flex; align-items: center; gap: 0.6rem; font-size: 0.8rem; min-height: 1.5em; }
.rule { flex: 1; min-width: 0.5rem; height: 1px; background: var(--border); }
.detail { text-align: center; }
.narrow-only { display: none; }
@media (max-width: 560px) {
  .bar.older { display: none; }
  .bars { gap: 3px; }
  .wide-only { display: none; }
  .narrow-only { display: inline; }
}
</style>
