<script setup lang="ts">
import type { MonitorState } from '../lib/types'
import { stateText, stateTone } from '../lib/format'

defineProps<{ state: MonitorState }>()
</script>

<template>
  <span class="badge" :class="stateTone(state)"><span class="dot" />{{ stateText[state] }}</span>
</template>

<style scoped>
.badge { display: inline-flex; align-items: center; gap: 0.4rem; font-size: 0.85rem; font-weight: 600; }
.dot { width: 0.6rem; height: 0.6rem; border-radius: 50%; background: var(--none); }
.good .dot { background: var(--good); }
.bad .dot { background: var(--bad); }
.good { color: var(--good); }
.bad { color: var(--bad); }
.none { color: var(--muted); }
</style>
