<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '@/api/client'
import { useAuthStore } from '@/stores/auth'
import type { Settings } from '@/api/types'

const settings = ref<Settings | null>(null)
const error = ref('')
const message = ref('')
const confirmation = ref('')
const enabled = ref(false)
const auth = useAuthStore()
const fields = ref({
  mfaRequiredForPrivilegedRoles: true,
  auditRetentionDays: 365,
  checkRetentionDays: 30,
  findingStaleAfterSeconds: 86400,
  findingRetentionDays: 90,
  sbomStaleAfterSeconds: 604800,
  ephemeralResourceRetentionDays: 7
})

async function load() {
  error.value = ''
  try {
    const result = await api.getSettings()
    settings.value = result
    enabled.value = result.singleOperatorMode
    fields.value = {
      mfaRequiredForPrivilegedRoles: result.mfaRequiredForPrivilegedRoles,
      auditRetentionDays: result.auditRetentionDays,
      checkRetentionDays: result.checkRetentionDays,
      findingStaleAfterSeconds: result.findingStaleAfterSeconds,
      findingRetentionDays: result.findingRetentionDays,
      sbomStaleAfterSeconds: result.sbomStaleAfterSeconds,
      ephemeralResourceRetentionDays: result.ephemeralResourceRetentionDays
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not load policy'
  }
}

onMounted(load)

async function save() {
  if (!settings.value) return
  error.value = ''
  message.value = ''
  try {
    settings.value = await api.updateSettings({...fields.value, version: settings.value.version})
    message.value = 'Policy updated.'
    await auth.refresh()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not update policy'
  }
}

async function toggleSingleOperator(next: boolean) {
  if (!settings.value) return
  error.value = ''
  message.value = ''
  try {
    settings.value = await api.setSingleOperatorMode(next, confirmation.value, settings.value.version)
    enabled.value = settings.value.singleOperatorMode
    confirmation.value = ''
    message.value = settings.value.singleOperatorMode ? 'Single-operator mode enabled.' : 'Single-operator mode disabled.'
    await auth.refresh()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not change single-operator mode'
  }
}
</script>

<template>
  <main>
    <h1>Instance policy</h1>
    <p v-if="settings?.installationCompletedAt" class="muted">
      Installed at {{ new Date(settings.installationCompletedAt).toLocaleString() }}.
      Audit events are retained for {{ settings.auditRetentionDays }} days.
    </p>
    <p v-if="message" role="status">{{ message }}</p>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <form v-if="settings" class="card stack" @submit.prevent="save">
      <label class="row">
        <input v-model="fields.mfaRequiredForPrivilegedRoles" type="checkbox" />
        Require MFA for ADMIN and OPERATOR
      </label>
      <label>Audit retention (days)
        <input v-model.number="fields.auditRetentionDays" type="number" min="1" max="3650" />
      </label>
      <label>Check retention (days)
        <input v-model.number="fields.checkRetentionDays" type="number" min="1" max="3650" />
      </label>
      <label>Finding staleness (seconds)
        <input v-model.number="fields.findingStaleAfterSeconds" type="number" min="60" max="31536000" />
      </label>
      <label>Finding retention (days)
        <input v-model.number="fields.findingRetentionDays" type="number" min="1" max="3650" />
      </label>
      <label>SBOM staleness (seconds)
        <input v-model.number="fields.sbomStaleAfterSeconds" type="number" min="60" max="31536000" />
      </label>
      <label>Ephemeral resource retention (days)
        <input v-model.number="fields.ephemeralResourceRetentionDays" type="number" min="1" max="365" />
      </label>
      <button type="submit">Save policy</button>
    </form>

    <section v-if="settings" class="card stack" style="margin-top: 1rem">
      <h2>Single-operator mode</h2>
      <p class="muted">
        This mode permits self-approval in later maintenance workflows. It is off by default and every
        toggle is audited with high severity.
      </p>
      <p><strong>Current state:</strong> {{ enabled ? 'Enabled' : 'Disabled' }}</p>
      <label v-if="!enabled">
        Type ENABLE SINGLE-OPERATOR MODE to confirm
        <input v-model="confirmation" />
      </label>
      <div class="row">
        <button v-if="!enabled" type="button" @click="toggleSingleOperator(true)">Enable</button>
        <button v-else type="button" class="secondary" @click="toggleSingleOperator(false)">Disable</button>
      </div>
    </section>
  </main>
</template>
