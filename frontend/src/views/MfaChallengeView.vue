<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const code = ref('')
const error = ref('')
const submitting = ref(false)
const auth = useAuthStore()
const router = useRouter()

async function submit() {
  error.value = ''
  submitting.value = true
  try {
    await auth.verifyMfa(code.value)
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
      <h1>Two-factor verification</h1>
      <p class="muted">Enter the six-digit code from your authenticator app.</p>
      <form @submit.prevent="submit">
        <label>
          Authentication code
          <input v-model="code" inputmode="numeric" pattern="[0-9]{6}" maxlength="6" autocomplete="one-time-code" required />
        </label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button type="submit" :disabled="submitting">{{ submitting ? 'Verifying…' : 'Verify' }}</button>
      </form>
    </div>
  </main>
</template>
