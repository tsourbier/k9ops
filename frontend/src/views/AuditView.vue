<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '@/api/client'
import type { AuditEvent } from '@/api/types'

const events = ref<AuditEvent[]>([])
const total = ref(0)
const page = ref(0)
const size = 25
const severity = ref('')
const action = ref('')
const actorType = ref('')
const from = ref('')
const to = ref('')
const error = ref('')
const loading = ref(false)

const actions = [
  'INSTALL_COMPLETED', 'INSTALL_REFUSED', 'AUTH_LOGIN', 'AUTH_FAILED', 'AUTHZ_DENIED', 'SESSION_REVOKED',
  'USER_CREATED', 'USER_UPDATED', 'USER_ROLE_CHANGED', 'USER_DEACTIVATED', 'USER_REACTIVATED',
  'USER_PASSWORD_RESET', 'USER_PASSWORD_CHANGED', 'USER_MFA_RESET', 'USER_UNLOCKED', 'MFA_ENROLLED',
  'POLICY_CHANGED', 'SECRET_ACCESSED'
]

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await api.listAuditEvents({
      page: page.value,
      size,
      severity: severity.value || undefined,
      action: action.value || undefined,
      actorType: actorType.value || undefined,
      from: from.value ? new Date(from.value).toISOString() : undefined,
      to: to.value ? new Date(to.value).toISOString() : undefined
    })
    events.value = result.items
    total.value = result.total
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not load the audit trail'
  } finally {
    loading.value = false
  }
}

onMounted(load)

function nextPage() {
  if ((page.value + 1) * size < total.value) {
    page.value += 1
    load()
  }
}

function previousPage() {
  if (page.value > 0) {
    page.value -= 1
    load()
  }
}
</script>

<template>
  <main>
    <h1>Audit trail</h1>
    <p class="muted">Read-only. Passwords, tokens and secrets are redacted before storage.</p>
    <form class="row" @submit.prevent="load">
      <select v-model="severity" aria-label="Severity">
        <option value="">All severities</option>
        <option value="INFO">INFO</option>
        <option value="WARNING">WARNING</option>
        <option value="HIGH">HIGH</option>
        <option value="CRITICAL">CRITICAL</option>
      </select>
      <select v-model="action" aria-label="Action">
        <option value="">All actions</option>
        <option v-for="name in actions" :key="name" :value="name">{{ name }}</option>
      </select>
      <select v-model="actorType" aria-label="Actor type">
        <option value="">All actors</option>
        <option value="USER">USER</option>
        <option value="SERVICE">SERVICE</option>
        <option value="SYSTEM">SYSTEM</option>
        <option value="UNAUTHENTICATED">UNAUTHENTICATED</option>
      </select>
      <label>From <input v-model="from" type="datetime-local" /></label>
      <label>To <input v-model="to" type="datetime-local" /></label>
      <button type="submit" class="secondary">Filter</button>
    </form>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="muted">Loading…</p>
    <table>
      <thead>
        <tr><th>Time</th><th>Action</th><th>Severity</th><th>Actor</th><th>Outcome</th><th>Target</th><th>Details</th></tr>
      </thead>
      <tbody>
        <tr v-for="event in events" :key="event.id">
          <td>{{ new Date(event.occurredAt).toLocaleString() }}</td>
          <td>{{ event.action }}</td>
          <td>{{ event.severity }}</td>
          <td>{{ event.actorType }}</td>
          <td>{{ event.outcome }}</td>
          <td>{{ event.targetType }}<span v-if="event.targetId"> · {{ event.targetId }}</span></td>
          <td>
            <details>
              <summary>View</summary>
              <pre class="secret">{{ JSON.stringify(event.details, null, 2) }}</pre>
              <p class="muted">Correlation: {{ event.correlationId }}</p>
            </details>
          </td>
        </tr>
        <tr v-if="!events.length">
          <td colspan="7" class="muted">No audit events match the current filters.</td>
        </tr>
      </tbody>
    </table>
    <div class="row" style="margin-top: 1rem">
      <button type="button" class="secondary" :disabled="page === 0" @click="previousPage">Previous</button>
      <span class="muted">Page {{ page + 1 }} · {{ total }} events</span>
      <button type="button" class="secondary" :disabled="(page + 1) * size >= total" @click="nextPage">Next</button>
    </div>
  </main>
</template>
