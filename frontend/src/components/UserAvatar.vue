<template>
  <span
    class="avatar-chip"
    :style="{ width: `${size}px`, height: `${size}px`, fontSize: `${Math.max(11, Math.round(size * 0.42))}px`, background: color }"
  >{{ initial }}</span>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  name: { type: String, default: '' },
  size: { type: Number, default: 32 },
})

const palette = ['#c56743', '#3f7d64', '#496b8a', '#a97728', '#7a5f92', '#b0576a', '#2f7f86']

const label = computed(() => (props.name || '?').trim() || '?')
const initial = computed(() => label.value.slice(0, 1).toUpperCase())
const color = computed(() => {
  let hash = 0
  for (const ch of label.value) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0
  return palette[hash % palette.length]
})
</script>