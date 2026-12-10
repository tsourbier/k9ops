<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/client'
import type { User, UserRole } from '@/api/types'
import TemporaryPasswordDialog from '@/components/TemporaryPasswordDialog.vue'

const route = useRoute()
const router = useRouter()
const id = typeof route.params.id === 'string' ? route.params.id : null
const email = ref('')
const displayName = ref('')
const role = ref<UserRole>('VIEWER')
const version = ref(0)
const error = ref('')
const submitting = ref(false)
const temporaryPassword = ref('')
const existing = ref<User | null>(null)

onMounted(async () => {
  if (!id) return
  try {
    const user = await api.getUser(id)
    existing.value = user
    email.value = user.email
    displayName.value = user.displayName
    role.value = user.role
    version.value = user.version
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not load user'
  }
})

async function submit() {
  error.value = ''
  submitting.value = true
  try {
    if (id) {
      await api.updateUser(id, {
        email: email.value,
        displayName: displayName.value,
        role: role.value,
        version: version.value
      })
      await router.push('/admin/users')
    } else {
      const created = await api.createUser(email.value, displayName.value, role.value)
      temporaryPassword.value = created.temporaryPassword
    }
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not save the user'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main>
    <div class="card">
      <h1>{{ id ? 'Edit user' : 'Create user' }}</h1>
      <form @submit.prevent="submit">
        <label>
          Email
          <input v-model="email" type="email" maxlength="255" required />
        </label>
        <label>
          Display name
          <input v-model="displayName" maxlength="120" required />
        </label>
        <label>
          Role
          <select v-model="role" :disabled="existing?.id === undefined ? false : false">
            <option value="VIEWER">VIEWER</option>
            <option value="OPERATOR">OPERATOR</option>
            <option value="ADMIN">ADMIN</option>
          </select>
        </label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <div class="row">
          <button type="submit" :disabled="submitting">{{ submitting ? 'Saving…' : 'Save' }}</button>
          <button type="button" class="secondary" @click="router.push('/admin/users')">Cancel</button>
        </div>
      </form>
    </div>
    <TemporaryPasswordDialog
      v-if="temporaryPassword"
      :password="temporaryPassword"
      @close="router.push('/admin/users')"
    />
  </main>
</template>
