<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { api } from '@/api/client'
import type { User, UserRole } from '@/api/types'
import TemporaryPasswordDialog from '@/components/TemporaryPasswordDialog.vue'

const users = ref<User[]>([])
const total = ref(0)
const page = ref(0)
const size = 20
const query = ref('')
const role = ref<UserRole | ''>('')
const active = ref('')
const error = ref('')
const temporaryPassword = ref('')
const loading = ref(false)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const result = await api.listUsers({
      page: page.value,
      size,
      query: query.value,
      role: role.value || undefined,
      active: active.value === '' ? undefined : active.value
    })
    users.value = result.items
    total.value = result.total
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not load users'
  } finally {
    loading.value = false
  }
}

onMounted(load)

async function deactivate(user: User) {
  if (!window.confirm(`Deactivate ${user.email}? Their sessions will be revoked.`)) return
  try {
    await api.deactivateUser(user.id)
    await load()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not deactivate user'
  }
}

async function reactivate(user: User) {
  try {
    await api.reactivateUser(user.id)
    await load()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not reactivate user'
  }
}

async function resetPassword(user: User) {
  if (!window.confirm(`Issue a one-time password for ${user.email}?`)) return
  try {
    const result = await api.resetUserPassword(user.id)
    temporaryPassword.value = result.temporaryPassword
    await load()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not reset the password'
  }
}

async function resetMfa(user: User) {
  if (!window.confirm(`Reset MFA for ${user.email}? Their sessions will be revoked.`)) return
  try {
    await api.resetUserMfa(user.id)
    await load()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not reset MFA'
  }
}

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
    <div class="row" style="justify-content: space-between">
      <h1>Users</h1>
      <RouterLink to="/admin/users/new">Create user</RouterLink>
    </div>
    <form class="row" @submit.prevent="load">
      <input v-model="query" placeholder="Search email or name" aria-label="Search users" />
      <select v-model="role" aria-label="Filter by role">
        <option value="">All roles</option>
        <option value="ADMIN">ADMIN</option>
        <option value="OPERATOR">OPERATOR</option>
        <option value="VIEWER">VIEWER</option>
      </select>
      <select v-model="active" aria-label="Filter by status">
        <option value="">All statuses</option>
        <option value="true">Active</option>
        <option value="false">Inactive</option>
      </select>
      <button type="submit" class="secondary">Search</button>
    </form>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="loading" class="muted">Loading…</p>
    <table>
      <thead>
        <tr>
          <th>Email</th><th>Name</th><th>Role</th><th>Status</th><th>MFA</th><th>Actions</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="user in users" :key="user.id">
          <td>{{ user.email }}</td>
          <td>{{ user.displayName }}</td>
          <td>{{ user.role }}</td>
          <td>{{ user.active ? 'Active' : 'Inactive' }}</td>
          <td>{{ user.mfaEnabled ? 'Enrolled' : 'Not enrolled' }}</td>
          <td>
            <div class="row">
              <RouterLink :to="`/admin/users/${user.id}/edit`">Edit</RouterLink>
              <button v-if="user.active" type="button" class="secondary" @click="deactivate(user)">Deactivate</button>
              <button v-else type="button" class="secondary" @click="reactivate(user)">Reactivate</button>
              <button type="button" class="secondary" @click="resetPassword(user)">Reset password</button>
              <button type="button" class="secondary" @click="resetMfa(user)">Reset MFA</button>
            </div>
          </td>
        </tr>
        <tr v-if="!users.length">
          <td colspan="6" class="muted">No users match the current filters.</td>
        </tr>
      </tbody>
    </table>
    <div class="row" style="margin-top: 1rem">
      <button type="button" class="secondary" :disabled="page === 0" @click="previousPage">Previous</button>
      <span class="muted">Page {{ page + 1 }} · {{ total }} users</span>
      <button type="button" class="secondary" :disabled="(page + 1) * size >= total" @click="nextPage">Next</button>
    </div>
    <TemporaryPasswordDialog
      v-if="temporaryPassword"
      :password="temporaryPassword"
      @close="temporaryPassword = ''"
    />
  </main>
</template>
