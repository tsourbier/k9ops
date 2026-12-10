<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '@/api/client'
import { useAuthStore } from '@/stores/auth'
import type { MfaEnrollmentStart } from '@/api/types'

const enrollment = ref<MfaEnrollmentStart | null>(null)
const code = ref('')
const error = ref('')
const submitting = ref(false)
const auth = useAuthStore()
const router = useRouter()

onMounted(async () => {
  try {
    enrollment.value = await api.startMfaEnrollment()
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Could not start enrollment'
  }
})

async function submit() {
  error.value = ''
  submitting.value = true
  try {
    await auth.verifyMfaEnrollment(code.value)
    await router.push('/')
  } catch (e) {
    error.value = e instanceof Error ? e.message : 'Verification failed'
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main>
    <div class="card">
      <h1>Enroll your authenticator</h1>
      <p class="muted">
        Add this secret to your authenticator app, then confirm with a six-digit code. The secret is shown once.
      </p>
      <div v-if="enrollment" class="stack">
        <p class="secret">{{ enrollment.secret }}</p>
        <p class="muted">Or open: <span class="secret">{{ enrollment.otpauthUri }}</span></p>
      </div>
      <form @submit.prevent="submit">
        <label>
          Authentication code
          <input v-model="code" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" autocomplete="one-time-code" required />
        </label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button type="submit" :disabled="submitting || !enrollment">
          {{ submitting ? 'Activating…' : 'Activate MFA' }}
        </button>
      </form>
    </div>
  </main>
</template>
