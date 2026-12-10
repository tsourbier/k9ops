<script setup lang="ts">
import { RouterLink } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
</script>

<template>
  <main>
    <div class="card stack">
      <h1>Profile</h1>
      <dl>
        <dt>Email</dt><dd>{{ auth.user?.email }}</dd>
        <dt>Display name</dt><dd>{{ auth.user?.displayName }}</dd>
        <dt>Role</dt><dd>{{ auth.user?.role }}</dd>
        <dt>MFA</dt><dd>{{ auth.user?.mfaEnabled ? 'Enrolled' : 'Not enrolled' }}</dd>
      </dl>
      <div class="row">
        <RouterLink to="/change-password">Change password</RouterLink>
        <RouterLink v-if="!auth.user?.mfaEnabled" to="/mfa/enroll">Enroll MFA</RouterLink>
      </div>
    </div>
  </main>
</template>
