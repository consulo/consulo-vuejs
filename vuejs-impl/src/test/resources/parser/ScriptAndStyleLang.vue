<template>
  <div class="box">{{ message }}</div>
</template>

<script setup lang="ts">
const message: string = 'hi';
</script>

<style lang="scss">
.box { .inner { color: red; } }
</style>
