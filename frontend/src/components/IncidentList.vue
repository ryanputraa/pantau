<script setup lang="ts">
import type { IncidentSummary } from '../lib/types'
import { dateTime, duration } from '../lib/format'

defineProps<{ incidents: IncidentSummary[]; showMonitor?: boolean }>()
</script>

<template>
  <p v-if="incidents.length === 0" class="muted none">No incidents in this period.</p>
  <ul v-else class="incidents">
    <li v-for="incident in incidents" :key="incident.monitorSlug + incident.startedAt" :class="{ open: !incident.resolvedAt }">
      <RouterLink v-if="showMonitor" :to="`/m/${incident.monitorSlug}`" class="monitor">{{ incident.monitorName }}</RouterLink>
      <span class="state">
        {{ incident.resolvedAt ? 'Resolved after' : 'Ongoing for' }} {{ duration(incident.durationSeconds) }}
      </span>
      <time :datetime="incident.startedAt">{{ dateTime(incident.startedAt) }}</time>
      <span v-if="incident.cause" class="cause">{{ incident.cause }}</span>
    </li>
  </ul>
</template>

<style scoped>
.incidents { list-style: none; padding: 0; margin: 0; display: grid; gap: 0.5rem; }
li {
  display: flex; flex-wrap: wrap; gap: 0.25rem 0.75rem; align-items: baseline;
  padding: 0.75rem 1rem; border: 1px solid var(--border); border-left: 4px solid var(--good); border-radius: 8px;
  background: var(--surface);
}
li.open { border-left-color: var(--bad); }
.monitor { font-weight: 600; color: var(--text); text-decoration: none; }
.monitor:hover { text-decoration: underline; }
.open .state { color: var(--bad); font-weight: 600; }
.none { margin: 0; }
time, .cause { color: var(--muted); font-size: 0.9rem; }
.cause { flex-basis: 100%; font-family: var(--mono); font-size: 0.8rem; }
</style>
