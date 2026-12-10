<script setup lang="ts">
defineProps<{ label: string; busy: boolean }>()
const emit = defineEmits<{ report: []; opened: [] }>()
function choose(event: MouseEvent) {
  (event.currentTarget as HTMLElement).closest('details')?.removeAttribute('open')
  emit('report')
}
</script>

<template>
  <details class="detail-more" name="detail-report-actions" @toggle="($event.currentTarget as HTMLDetailsElement).open && emit('opened')">
    <summary class="detail-more-trigger" :aria-label="label + '更多操作'">⋯</summary>
    <span class="detail-more-actions">
      <button class="secondary-button" type="button" :disabled="busy" @click="choose">举报{{ label }}</button>
    </span>
  </details>
</template>

<style scoped>
details { margin-left:auto; flex:none; width:max-content; }
summary { list-style:none; cursor:pointer; display:grid; place-items:center; width:32px; height:30px; border-radius:50%; color:var(--muted); font-size:1.2rem; }
summary::-webkit-details-marker { display:none; }
details[open] summary { color:var(--accent); background:#302723; }
.detail-more-actions { z-index:2; }
</style>
