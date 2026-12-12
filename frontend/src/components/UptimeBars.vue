<script setup lang="ts">
import type { DayBar } from '../lib/types'
import { barTone, dateLabel, percent } from '../lib/format'

defineProps<{ days: DayBar[] }>()

function label(day: DayBar): string {
  const parts = [dateLabel(day.date)]
  parts.push(day.checks ? `${percent(day.uptime)} up (${day.checks} checks)` : 'no data')
  if (day.incidents) parts.push(day.incidents === 1 ? '1 incident' : `${day.incidents} incidents`)
  return parts.join(' · ')
}
</script>

<template>
  <div class="bars" role="list">
    <span
      v-for="day in days"
      :key="day.date"
      role="listitem"
      class="bar"
      :class="[barTone(day.uptime), { incident: day.incidents > 0 }]"
      :title="label(day)"
      :aria-label="label(day)"
    />
  </div>
</template>

<style scoped>
.bars {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: 1fr;
  gap: 2px;
  height: 32px;
}
.bar {
  border-radius: 2px;
  background: var(--none);
}
.bar.good { background: var(--good); }
.bar.warn { background: var(--warn); }
.bar.bad { background: var(--bad); }
.bar:hover { opacity: 0.7; }
</style>
