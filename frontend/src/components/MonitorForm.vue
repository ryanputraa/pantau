<script setup lang="ts">
import { reactive, watch } from 'vue'
import type { Monitor, MonitorRequest, MonitorType } from '../lib/types'

const props = defineProps<{ monitor?: Monitor | null; errors?: Record<string, string>; busy?: boolean }>()
const emit = defineEmits<{ submit: [MonitorRequest]; cancel: [] }>()

interface FormState {
  name: string
  slug: string
  type: MonitorType
  target: string
  // Number inputs hand v-model a number once edited, so these can be either.
  intervalSeconds: string | number
  timeoutMs: string | number
  expectedStatus: string
  keyword: string
  failureThreshold: string | number
  publicVisible: boolean
}

function fromMonitor(m?: Monitor | null): FormState {
  return {
    name: m?.name ?? '',
    slug: m?.slug ?? '',
    type: m?.type ?? 'HTTP',
    target: m?.target ?? '',
    intervalSeconds: String(m?.intervalSeconds ?? 60),
    timeoutMs: String(m?.timeoutMs ?? 10000),
    expectedStatus: m?.expectedStatus ?? '',
    keyword: m?.keyword ?? '',
    failureThreshold: String(m?.failureThreshold ?? 2),
    publicVisible: m?.publicVisible ?? true,
  }
}

const form = reactive<FormState>(fromMonitor(props.monitor))
watch(
  () => props.monitor,
  (m) => Object.assign(form, fromMonitor(m)),
)

const number = (v: string | number) => (String(v).trim() === '' ? null : Number(v))
const text = (s: string) => (s.trim() === '' ? null : s.trim())

function submit() {
  const http = form.type === 'HTTP'
  emit('submit', {
    name: form.name.trim(),
    slug: text(form.slug),
    type: form.type,
    target: form.target.trim(),
    intervalSeconds: number(form.intervalSeconds),
    timeoutMs: number(form.timeoutMs),
    expectedStatus: http ? text(form.expectedStatus) : null,
    keyword: http ? text(form.keyword) : null,
    failureThreshold: number(form.failureThreshold),
    publicVisible: form.publicVisible,
  })
}
</script>

<template>
  <form class="monitor-form" @submit.prevent="submit">
    <label>
      Name
      <input v-model="form.name" name="name" required maxlength="120" />
      <small v-if="errors?.name" class="error">{{ errors.name }}</small>
    </label>
    <label>
      Type
      <select v-model="form.type" name="type">
        <option value="HTTP">HTTP(S)</option>
        <option value="TCP">TCP port</option>
      </select>
    </label>
    <label class="wide">
      {{ form.type === 'HTTP' ? 'URL' : 'Host and port' }}
      <input
        v-model="form.target"
        name="target"
        required
        :placeholder="form.type === 'HTTP' ? 'https://example.com/health' : 'db.example.com:5432'"
      />
      <small v-if="errors?.target" class="error">{{ errors.target }}</small>
    </label>
    <label>
      Check every (seconds)
      <input v-model="form.intervalSeconds" name="intervalSeconds" type="number" min="10" />
      <small v-if="errors?.intervalSeconds" class="error">{{ errors.intervalSeconds }}</small>
    </label>
    <label>
      Timeout (ms)
      <input v-model="form.timeoutMs" name="timeoutMs" type="number" min="100" max="60000" />
    </label>
    <label>
      Down after failures
      <input v-model="form.failureThreshold" name="failureThreshold" type="number" min="1" max="10" />
    </label>
    <template v-if="form.type === 'HTTP'">
      <label>
        Expected status
        <input v-model="form.expectedStatus" name="expectedStatus" placeholder="200-399" />
        <small v-if="errors?.expectedStatus" class="error">{{ errors.expectedStatus }}</small>
      </label>
      <label>
        Body must contain
        <input v-model="form.keyword" name="keyword" placeholder="optional" />
      </label>
    </template>
    <label>
      Slug
      <input v-model="form.slug" name="slug" placeholder="made from the name" />
      <small v-if="errors?.slug" class="error">{{ errors.slug }}</small>
    </label>
    <label class="check">
      <input v-model="form.publicVisible" name="publicVisible" type="checkbox" />
      Show on the status page
    </label>
    <div class="actions wide">
      <button type="submit" class="primary" :disabled="busy">{{ monitor ? 'Save changes' : 'Add monitor' }}</button>
      <button type="button" @click="emit('cancel')">Cancel</button>
    </div>
  </form>
</template>

<style scoped>
.monitor-form { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 0.75rem 1rem; }
label { display: grid; gap: 0.25rem; font-size: 0.85rem; color: var(--muted); }
label.check { display: flex; align-items: center; gap: 0.5rem; color: var(--text); }
.wide { grid-column: 1 / -1; }
.error { color: var(--bad); }
.actions { display: flex; gap: 0.5rem; }
</style>
