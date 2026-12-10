<script setup lang="ts">
defineProps<{ password: string; title?: string }>()
defineEmits<{ close: [] }>()
</script>

<template>
  <div class="overlay" role="dialog" aria-modal="true" :aria-label="title ?? 'One-time temporary password'">
    <div class="card dialog">
      <h2>{{ title ?? 'One-time temporary password' }}</h2>
      <p class="muted">Copy this password now. It is shown once and cannot be retrieved again.</p>
      <p class="secret">{{ password }}</p>
      <button type="button" @click="$emit('close')">Dismiss</button>
    </div>
  </div>
</template>

<style scoped>
.overlay {
  position: fixed;
  inset: 0;
  background: rgb(0 0 0 / 55%);
  display: grid;
  place-items: center;
  padding: 1rem;
  z-index: 10;
}
.dialog { max-width: 460px; width: 100%; }
</style>
