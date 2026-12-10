<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { routeForSessionState } from '@/auth/policy'

const currentPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const error = ref('')
const submitting = ref(false)
const auth = useAuthStore()
const router = useRouter()

async function submit() {
  error.value = ''
  submitting.value = true
  try {
    const response = await auth.changePassword(currentPassword.value, newPassword.value, confirmPassword.value)
    await router.push(routeForSessionState(response.state) ?? '/')
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Password change failed'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main>
    <div class="card">
      <h1>Change password</h1>
      <p v-if="auth.sessionState === 'PASSWORD_CHANGE_REQUIRED'" class="muted">
        You must change your temporary password before continuing.
      </p>
      <form @submit.prevent="submit">
        <label>
          Current password
          <input v-model="currentPassword" type="password" autocomplete="current-password" required />
        </label>
        <label>
          New password
          <input v-model="newPassword" type="password" autocomplete="new-password" minlength="12" maxlength="128" required />
        </label>
        <label>
          Confirm new password
          <input v-model="confirmPassword" type="password" autocomplete="new-password" minlength="12" maxlength="128" required />
        </label>
        <p class="muted">Use at least 12 characters. Do not reuse your email or display name.</p>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button type="submit" :disabled="submitting">{{ submitting ? 'Saving…' : 'Change password' }}</button>
      </form>
    </div>
  </main>
</template>
