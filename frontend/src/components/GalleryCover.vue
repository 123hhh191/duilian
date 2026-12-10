<script setup lang="ts">
import { computed, ref } from 'vue'
import type { SquareWork, Work } from '../works'

const props = defineProps<{ work: SquareWork | Work }>()
const preview = computed(() => {
  const work = props.work
  if ('publicSubmissionId' in work) {
    return '/api/v1/square/works/' + work.id + '/preview?publicSubmissionId=' + encodeURIComponent(work.publicSubmissionId)
  }
  return '/api/v1/works/' + work.id + '/preview?revision=' + encodeURIComponent(work.draftVersion)
})
const failed = ref('')
</script>

<template>
  <span class="cover">
    <img v-if="failed !== preview" :key="preview" :src="preview" loading="lazy"
      :alt="[work.upperLine, work.lowerLine].join('，')" @error="failed = ($event.target as HTMLImageElement).getAttribute('src') || ''">
    <span v-else role="status">作品图片加载失败</span>
  </span>
</template>

<style scoped>
.cover { display:grid; place-items:center; width:100%; aspect-ratio:6 / 5; border-radius:5px;
  overflow:hidden; background:#232120; color:var(--muted); }
img { display:block; width:100%; height:100%; object-fit:contain; }
</style>
