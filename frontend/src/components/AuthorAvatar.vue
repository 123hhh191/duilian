<script setup lang="ts">
import { computed, ref } from 'vue'
import type { SquareWork } from '../works'
const props = defineProps<{ author: Pick<SquareWork['author'], 'id' | 'loginName' | 'nickname' | 'avatarUrl'> }>()
const failed = ref('')
const name = computed(() => props.author.nickname || props.author.loginName)
const colors = ['#805145', '#4f6860', '#635d79', '#81663f', '#476579']
const color = computed(() => colors[Number(BigInt(props.author.id) % BigInt(colors.length))])
</script>

<template>
  <span class="author-avatar" aria-hidden="true" :style="{backgroundColor: color}">
    {{ [...name].at(-1) }}
    <img v-if="author.avatarUrl && author.avatarUrl !== failed" :src="author.avatarUrl" alt="" loading="lazy"
      @error="failed = ($event.target as HTMLImageElement).getAttribute('src') || ''">
  </span>
</template>

<style scoped>
.author-avatar { display: inline-grid; place-items: center; position: relative; width: 32px; height: 32px;
  flex: none; border-radius: 50%; overflow: hidden; color: #fff3dd; font: 600 15px var(--display); }
img { position: absolute; inset: 0; width: 100%; height: 100%; object-fit: cover; }
</style>
