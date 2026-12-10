<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { navItems } from '@/auth/policy'

const auth = useAuthStore()
const router = useRouter()
const items = computed(() => navItems(auth.user?.role))

async function signOut() {
  await auth.logout()
  await router.push('/login')
}
</script>

<template>
  <div>
    <div v-if="auth.singleOperatorEnabled" class="banner" role="status" aria-live="polite">
      Single-operator mode is enabled. State-changing operations are not independently reviewed.
    </div>
    <header class="app-header">
      <div class="row">
        <strong>K9Ops</strong>
        <span class="muted">{{ auth.user?.email }} · {{ auth.user?.role }}</span>
      </div>
      <nav aria-label="Primary">
        <RouterLink v-for="item in items" :key="item.to" :to="item.to">{{ item.label }}</RouterLink>
        <button type="button" class="secondary" @click="signOut">Sign out</button>
      </nav>
    </header>
    <main>
      <slot />
    </main>
  </div>
</template>

<style scoped>
.app-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 1rem;
  padding: 0.85rem 1.5rem;
  background: var(--surface);
  border-bottom: 1px solid var(--border);
  flex-wrap: wrap;
}
nav { display: flex; gap: 1rem; align-items: center; flex-wrap: wrap; }
nav a { color: var(--text); text-decoration: none; font-weight: 600; }
nav a.router-link-active { text-decoration: underline; }
</style>
