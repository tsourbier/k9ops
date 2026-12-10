<script setup lang="ts">
import { computed } from 'vue'
import { useAuthStore } from '@/stores/auth'
import AppShell from '@/components/AppShell.vue'

const auth = useAuthStore()
const authenticated = computed(() => auth.isAuthenticated)
</script>

<template>
  <AppShell v-if="authenticated">
    <RouterView />
  </AppShell>
  <RouterView v-else />
</template>
