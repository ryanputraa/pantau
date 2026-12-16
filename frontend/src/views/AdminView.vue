<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { ApiError, api, getToken, setToken } from '../lib/api'
import type { Monitor, MonitorRequest } from '../lib/types'
import { timeAgo } from '../lib/format'
import MonitorForm from '../components/MonitorForm.vue'
import StateBadge from '../components/StateBadge.vue'

type Action = 'check' | 'pause' | 'resume' | 'delete'
type Notice = { tone: 'good' | 'bad' | 'info'; text: string }

const signedIn = ref(false)
const loading = ref(false)
const tokenInput = ref('')
const signInError = ref<string | null>(null)
const monitors = ref<Monitor[]>([])
const editing = ref<Monitor | null>(null)
const showForm = ref(false)
const formSection = ref<HTMLElement | null>(null)
const errors = ref<Record<string, string>>({})
const notice = ref<Notice | null>(null)
const saving = ref(false)
const working = ref<number | null>(null)

const describe = (e: unknown) => (e instanceof Error ? e.message : String(e))

async function load() {
  loading.value = true
  try {
    monitors.value = await api.monitors()
    signedIn.value = true
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) {
      signOut()
      signInError.value = 'Your token is no longer accepted. Sign in again.'
    } else {
      notice.value = { tone: 'bad', text: `Couldn't load the monitors: ${describe(e)}` }
    }
  } finally {
    loading.value = false
  }
}

async function signIn() {
  signInError.value = null
  setToken(tokenInput.value.trim())
  try {
    await api.checkToken()
    tokenInput.value = ''
    await load()
  } catch (e) {
    setToken(null)
    signInError.value = e instanceof ApiError && e.status === 401
      ? 'That token was not accepted.'
      : `Couldn't reach pantau: ${describe(e)}`
  }
}

function signOut() {
  setToken(null)
  signedIn.value = false
  monitors.value = []
  showForm.value = false
  notice.value = null
}

async function openForm(m: Monitor | null) {
  editing.value = m
  errors.value = {}
  showForm.value = true
  await nextTick()
  formSection.value?.scrollIntoView({ block: 'nearest' })
  formSection.value?.querySelector('input')?.focus()
}

async function save(body: MonitorRequest) {
  saving.value = true
  errors.value = {}
  try {
    if (editing.value) await api.updateMonitor(editing.value.id, body)
    else await api.createMonitor(body)
    showForm.value = false
    notice.value = { tone: 'good', text: `Saved ${body.name}.` }
    await load()
  } catch (e) {
    if (e instanceof ApiError && Object.keys(e.fields).length) errors.value = e.fields
    else notice.value = { tone: 'bad', text: `Couldn't save: ${describe(e)}` }
  } finally {
    saving.value = false
  }
}

async function act(m: Monitor, action: Action) {
  if (action === 'delete' && !window.confirm(`Delete ${m.name} and all its history?`)) return
  working.value = m.id
  try {
    if (action === 'check') {
      const o = await api.checkNow(m.id)
      const latency = o.latencyMs != null ? ` in ${o.latencyMs} ms` : ''
      notice.value = { tone: o.up ? 'good' : 'bad', text: `${m.name} is ${o.up ? 'up' : 'down'}${latency}: ${o.message}` }
    } else if (action === 'pause') {
      await api.pause(m.id)
      notice.value = { tone: 'info', text: `Paused ${m.name}.` }
    } else if (action === 'resume') {
      await api.resume(m.id)
      notice.value = { tone: 'info', text: `Resumed ${m.name}. It will be checked within a few seconds.` }
    } else {
      await api.deleteMonitor(m.id)
      notice.value = { tone: 'info', text: `Deleted ${m.name}.` }
    }
    await load()
  } catch (e) {
    notice.value = { tone: 'bad', text: describe(e) }
  } finally {
    working.value = null
  }
}

onMounted(() => {
  if (getToken()) load()
})
</script>

<template>
  <main class="container">
    <header class="page-header">
      <h1>Monitors</h1>
      <div v-if="signedIn" class="actions">
        <button class="primary" @click="openForm(null)">Add monitor</button>
        <button @click="signOut">Sign out</button>
      </div>
    </header>

    <p v-if="notice" class="banner notice" :class="notice.tone" role="status">
      <span>{{ notice.text }}</span>
      <button class="link spacer" aria-label="Dismiss" @click="notice = null">Dismiss</button>
    </p>

    <div v-if="loading && !signedIn" class="skeleton" style="height: 12rem" aria-busy="true" aria-label="Loading" />

    <form v-else-if="!signedIn" class="card signin" @submit.prevent="signIn">
      <h2>Sign in</h2>
      <label for="token">Admin token</label>
      <input
        id="token"
        v-model="tokenInput"
        type="password"
        autocomplete="current-password"
        required
        :aria-invalid="signInError ? 'true' : undefined"
        aria-describedby="token-help"
      />
      <p v-if="signInError" class="error" role="alert">{{ signInError }}</p>
      <button class="primary" type="submit">Sign in</button>
      <p id="token-help" class="muted small">
        Set it with <code>PANTAU_ADMIN_TOKEN</code>, or copy the one pantau printed to its log when it started.
      </p>
    </form>

    <template v-else>
      <section v-if="showForm" ref="formSection" class="card" aria-labelledby="form-title">
        <h2 id="form-title">{{ editing ? `Edit ${editing.name}` : 'New monitor' }}</h2>
        <MonitorForm :monitor="editing" :errors="errors" :busy="saving" @submit="save" @cancel="showForm = false" />
      </section>

      <section class="card list" aria-label="All monitors">
        <div v-if="monitors.length === 0" class="empty">
          <p><strong>No monitors yet.</strong></p>
          <p class="muted">Add a URL or a host and port, and pantau starts checking it straight away.</p>
          <button class="primary" @click="openForm(null)">Add your first monitor</button>
        </div>
        <ul v-else class="monitors">
          <li v-for="m in monitors" :key="m.id" :aria-busy="working === m.id ? 'true' : undefined">
            <div class="head">
              <strong class="name">{{ m.name }}</strong>
              <span v-if="!m.publicVisible" class="tag">private</span>
              <StateBadge :state="m.state" />
            </div>
            <div class="mono target">
              <span class="type">{{ m.type }}</span> {{ m.target }}
            </div>
            <div class="muted small">
              Every {{ m.intervalSeconds }}s · last checked {{ timeAgo(m.lastCheckedAt) }}<template v-if="m.lastMessage">
                · {{ m.lastMessage }}</template>
            </div>
            <div class="row-actions">
              <button :disabled="working === m.id" @click="act(m, 'check')">
                {{ working === m.id ? 'Working…' : 'Check now' }}
              </button>
              <button :disabled="working === m.id" @click="openForm(m)">Edit</button>
              <button v-if="m.enabled" :disabled="working === m.id" @click="act(m, 'pause')">Pause</button>
              <button v-else :disabled="working === m.id" @click="act(m, 'resume')">Resume</button>
              <button class="danger" :disabled="working === m.id" @click="act(m, 'delete')">Delete</button>
            </div>
          </li>
        </ul>
      </section>
    </template>
  </main>
</template>

<style scoped>
.actions, .row-actions { display: flex; gap: 0.4rem; flex-wrap: wrap; }
.notice { font-weight: 500; }
.signin { display: grid; gap: 0.5rem; max-width: 380px; }
.signin h2 { margin: 0 0 0.25rem; }
.signin label { font-size: 0.85rem; color: var(--muted); }
.signin button { justify-self: start; margin-top: 0.25rem; }
.signin p { margin: 0; }
.error { color: var(--bad); font-size: 0.85rem; }
code { font-family: var(--mono); font-size: 0.85em; }
.list { padding: 0; }
.empty { padding: 1.5rem 1.25rem; }
.empty p { margin: 0 0 0.5rem; }
.empty button { margin-top: 0.5rem; }
.monitors { list-style: none; margin: 0; padding: 0; }
.monitors li {
  display: grid; grid-template-columns: 1fr auto; gap: 0.3rem 1rem; padding: 1rem 1.25rem;
  border-bottom: 1px solid var(--border);
}
.monitors li:last-child { border-bottom: none; }
.head { display: flex; align-items: center; gap: 0.5rem; flex-wrap: wrap; }
.head :deep(.badge) { margin-left: 0.25rem; }
.target, .muted.small { grid-column: 1; }
.type { color: var(--muted); }
.row-actions { grid-column: 2; grid-row: 1 / span 3; align-self: center; justify-content: flex-end; }
.tag {
  font-size: 0.7rem; text-transform: uppercase; letter-spacing: 0.04em; color: var(--muted);
  border: 1px solid var(--border); border-radius: 999px; padding: 0 0.45rem;
}
@media (max-width: 640px) {
  .monitors li { grid-template-columns: 1fr; padding: 1rem; }
  .row-actions { grid-column: 1; grid-row: auto; justify-content: flex-start; margin-top: 0.4rem; }
  .row-actions button { padding: 0.3rem 0.6rem; font-size: 0.85rem; }
}
</style>
