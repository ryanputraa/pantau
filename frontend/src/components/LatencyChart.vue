<script setup lang="ts">
import { computed } from 'vue'
import type { RecentCheck } from '../lib/types'

const props = withDefaults(defineProps<{ checks: RecentCheck[]; height?: number }>(), { height: 120 })

const WIDTH = 600

/** Line through the up checks' latency, with a red tick where a check failed. */
const chart = computed(() => {
  const n = props.checks.length
  const values = props.checks.map((c) => (c.up ? c.latencyMs : null))
  const max = Math.max(1, ...values.filter((v): v is number => v != null))
  const x = (i: number) => (n <= 1 ? WIDTH / 2 : (i / (n - 1)) * WIDTH)
  const y = (v: number) => props.height - 4 - (v / max) * (props.height - 12)
  let path = ''
  let pen = false
  values.forEach((v, i) => {
    if (v == null) {
      pen = false
      return
    }
    path += `${pen ? 'L' : 'M'}${x(i).toFixed(1)},${y(v).toFixed(1)} `
    pen = true
  })
  const failures = props.checks.flatMap((c, i) => (c.up ? [] : [x(i)]))
  return { path: path.trim(), failures, max }
})
</script>

<template>
  <figure class="chart">
    <svg :viewBox="`0 0 ${WIDTH} ${height}`" preserveAspectRatio="none" role="img" aria-label="Response time">
      <line
        v-for="(fx, i) in chart.failures"
        :key="i"
        class="fail"
        :x1="fx"
        :x2="fx"
        y1="0"
        :y2="height"
      />
      <path v-if="chart.path" class="line" :d="chart.path" vector-effect="non-scaling-stroke" />
    </svg>
    <figcaption>Peak {{ chart.max }} ms over the last {{ checks.length }} checks</figcaption>
  </figure>
</template>

<style scoped>
.chart { margin: 0; }
svg { width: 100%; height: 120px; display: block; }
.line { fill: none; stroke: var(--accent); stroke-width: 2; }
.fail { stroke: var(--bad); stroke-width: 3; opacity: 0.5; }
figcaption { color: var(--muted); font-size: 0.8rem; margin-top: 0.25rem; }
</style>
