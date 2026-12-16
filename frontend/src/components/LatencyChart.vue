<script setup lang="ts">
import { computed } from 'vue'
import type { RecentCheck } from '../lib/types'

const props = withDefaults(defineProps<{ checks: RecentCheck[]; height?: number }>(), { height: 120 })

const WIDTH = 600

/** A line through the up checks' response times, broken at failed checks, which get a red mark. */
const chart = computed(() => {
  const n = props.checks.length
  const values = props.checks.map((c) => (c.up ? c.latencyMs : null))
  const measured = values.filter((v): v is number => v != null)
  const max = Math.max(1, ...measured)
  const avg = measured.length ? Math.round(measured.reduce((a, b) => a + b, 0) / measured.length) : null
  const x = (i: number) => (n <= 1 ? WIDTH / 2 : (i / (n - 1)) * WIDTH)
  const y = (v: number) => props.height - 2 - (v / max) * (props.height - 10)

  // Each unbroken run of up checks becomes one line and one filled area under it.
  const runs: Array<Array<[number, number]>> = []
  let run: Array<[number, number]> = []
  values.forEach((v, i) => {
    if (v == null) {
      if (run.length) runs.push(run)
      run = []
    } else {
      run.push([x(i), y(v)])
    }
  })
  if (run.length) runs.push(run)

  const pt = ([px, py]: [number, number]) => `${px.toFixed(1)},${py.toFixed(1)}`
  const line = runs.map((r) => `M${r.map(pt).join(' L')}`).join(' ')
  const area = runs
    .filter((r) => r.length > 1)
    .map((r) => `M${r[0][0].toFixed(1)},${props.height} L${r.map(pt).join(' L')} L${r[r.length - 1][0].toFixed(1)},${props.height} Z`)
    .join(' ')
  const failures = props.checks.flatMap((c, i) => (c.up ? [] : [x(i)]))
  return { line, area, failures, max, avg }
})

const label = computed(() => {
  const { avg, max, failures } = chart.value
  const failed = failures.length === 1 ? '1 failed check' : `${failures.length} failed checks`
  return avg == null
    ? `No response times in the last ${props.checks.length} checks.`
    : `Response time over the last ${props.checks.length} checks: average ${avg} ms, peak ${max} ms, ${failed}.`
})
</script>

<template>
  <figure class="chart">
    <svg :viewBox="`0 0 ${WIDTH} ${height}`" preserveAspectRatio="none" role="img" :aria-label="label">
      <path v-if="chart.area" class="area" :d="chart.area" />
      <line
        v-for="(fx, i) in chart.failures"
        :key="i"
        class="fail"
        :x1="fx"
        :x2="fx"
        y1="0"
        :y2="height"
        vector-effect="non-scaling-stroke"
      />
      <path v-if="chart.line" class="line" :d="chart.line" vector-effect="non-scaling-stroke" />
    </svg>
    <figcaption>
      <span v-if="chart.avg != null">Average {{ chart.avg }} ms · peak {{ chart.max }} ms</span>
      <span>Last {{ checks.length }} checks</span>
    </figcaption>
  </figure>
</template>

<style scoped>
.chart { margin: 0; }
svg { width: 100%; height: 120px; display: block; overflow: visible; }
.area { fill: var(--accent); opacity: 0.12; }
.line { fill: none; stroke: var(--accent); stroke-width: 2; stroke-linejoin: round; }
.fail { stroke: var(--bad); stroke-width: 3; opacity: 0.55; }
figcaption {
  display: flex; justify-content: space-between; gap: 1rem; flex-wrap: wrap;
  color: var(--muted); font-size: 0.8rem; margin-top: 0.4rem;
}
</style>
