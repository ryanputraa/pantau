<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ApiError, api, getToken, setToken } from '../lib/api'
import type { Monitor, MonitorRequest } from '../lib/types'
import { timeAgo } from '../lib/format'
import MonitorForm from '../components/MonitorForm.vue'
import StateBadge from '../components/StateBadge.vue'

const signedIn = ref(false)
const tokenInput = ref('')
const monitors = ref<Monitor[]>([])
const editing = ref<Monitor | null>(null)
const showForm = ref(false)
const errors = ref<Record<string, string>>({})
const message = ref<string | null>(null)
const busy = ref(false)

async function load() {
  try {
    monitors.value = await api.monitors()
    signedIn.value = true
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) {
      signedIn.value = false
      setToken(null)
    } else {
      message.value = e instanceof Error ? e.message : String(e)
    }
  }
}

async function signIn() {
  setToken(tokenInput.value.trim())
  try {
    await api.checkToken()
    tokenInput.value = ''
    await load()
  } catch {
    setToken(null)
    message.value = 'That token was not accepted.'
  }
}

function signOut() {
  setToken(null)
  signedIn.value = false
  monitors.value = []
}

function openForm(m: Monitor | null) {
  editing.value = m
  errors.value = {}
  showForm.value = true
}

async function save(body: MonitorRequest) {
  busy.value = true
  errors.value = {}
  try {
    if (editing.value) await api.updateMonitor(editing.value.id, body)
    else await api.createMonitor(body)
    showForm.value = false
    message.value = `Saved ${body.name}.`
    await load()
  } catch (e) {
    if (e instanceof ApiError) {
      errors.value = e.fields
      message.value = Object.keys(e.fields).length ? null : e.message
    }
  } finally {
    busy.value = false
  }
}

async function act(m: Monitor, action: 'check' | 'pause' | 'resume' | 'delete') {
  try {
    if (action === 'check') {
      const outcome = await api.checkNow(m.id)
      message.value = `${m.name}: ${outcome.up ? 'up' : 'down'}${outcome.latencyMs != null ? ` in ${outcome.latencyMs} ms` : ''} (${outcome.message})`
    } else if (action === 'pause') await api.pause(m.id)
    else if (action === 'resume') await api.resume(m.id)
    else {
      if (!window.confirm(`Delete ${m.name} and all its history?`)) return
      await api.deleteMonitor(m.id)
      message.value = `Deleted ${m.name}.`
    }
    await load()
  } catch (e) {
    message.value = e instanceof Error ? e.message : String(e)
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

    <p v-if="message" class="banner info" role="status">{{ message }}</p>

    <form v-if="!signedIn" class="card signin" @submit.prevent="signIn">
      <label>
        Admin token
        <input v-model="tokenInput" type="password" autocomplete="current-password" required />
      </label>
      <button class="primary" type="submit">Sign in</button>
      <p class="muted small">Set it with PANTAU_ADMIN_TOKEN, or copy the one pantau printed when it started.</p>
    </form>

    <template v-else>
      <section v-if="showForm" class="card">
        <h2>{{ editing ? `Edit ${editing.name}` : 'New monitor' }}</h2>
        <MonitorForm :monitor="editing" :errors="errors" :busy="busy" @submit="save" @cancel="showForm = false" />
      </section>

      <section class="card">
        <p v-if="monitors.length === 0" class="muted">No monitors yet.</p>
        <table v-else>
          <thead>
            <tr><th>Name</th><th>State</th><th>Target</th><th>Last check</th><th></th></tr>
          </thead>
          <tbody>
            <tr v-for="m in monitors" :key="m.id">
              <td>
                <strong>{{ m.name }}</strong>
                <span v-if="!m.publicVisible" class="muted small"> · private</span>
              </td>
              <td><StateBadge :state="m.state" /></td>
              <td class="mono">{{ m.type }} {{ m.target }}</td>
              <td class="muted" :title="m.lastMessage ?? ''">{{ timeAgo(m.lastCheckedAt) }}</td>
              <td class="row-actions">
                <button @click="act(m, 'check')">Check now</button>
                <button @click="openForm(m)">Edit</button>
                <button v-if="m.enabled" @click="act(m, 'pause')">Pause</button>
                <button v-else @click="act(m, 'resume')">Resume</button>
                <button class="danger" @click="act(m, 'delete')">Delete</button>
              </td>
            </tr>
          </tbody>
        </table>
      </section>
    </template>
  </main>
</template>

<style scoped>
.actions, .row-actions { display: flex; gap: 0.4rem; flex-wrap: wrap; }
.signin { display: grid; gap: 0.75rem; max-width: 360px; }
.signin label { display: grid; gap: 0.25rem; }
.small { font-size: 0.8rem; }
.mono { font-family: var(--mono); font-size: 0.8rem; word-break: break-all; }
</style>
