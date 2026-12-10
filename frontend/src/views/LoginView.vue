<script setup lang="ts">
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { routeForSessionState } from '@/auth/policy'

const email = ref('')
const password = ref('')
const submitting = ref(false)
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

async function submit() {
  submitting.value = true
  try {
    const response = await auth.login(email.value, password.value)
    const next = routeForSessionState(response.state)
    if (next) {
      await router.push(next)
    } else {
      const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
      await router.push(redirect)
    }
  } catch {
    // The store exposes a generic failure; never reveal whether the account exists.
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <main>
    <div class="card">
      <h1>Sign in to K9Ops</h1>
      <p class="muted">Use the administrator or user account issued by your operator.</p>
      <form @submit.prevent="submit">
        <label>
          Email
          <input v-model="email" type="email" autocomplete="username" required maxlength="255" />
        </label>
        <label>
          Password
          <input v-model="password" type="password" autocomplete="current-password" required />
        </label>
        <p v-if="auth.error" class="error" role="alert">{{ auth.error }}</p>
        <p v-if="auth.lockoutSeconds" class="error" role="alert">
          Too many attempts. Try again in {{ Math.ceil(auth.lockoutSeconds / 60) }} minutes.
        </p>
        <button type="submit" :disabled="submitting">{{ submitting ? 'Signing in…' : 'Sign in' }}</button>
      </form>
    </div>
  </main>
</template>
