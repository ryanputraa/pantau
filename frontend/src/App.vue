<script setup lang="ts">
import { RouterLink, RouterView } from 'vue-router'
</script>

<template>
  <RouterView />
  <footer class="container footer">
    <RouterLink to="/">Status</RouterLink>
    <RouterLink to="/admin">Admin</RouterLink>
    <span>Powered by pantau</span>
  </footer>
</template>
