<script setup lang="ts">
import { computed } from 'vue'
import type { ThemeId } from '../couplets'

const props = defineProps<{ title: string; upper: string; lower: string; theme: ThemeId }>()
const longestLine = computed(() => Math.max(7, [...props.upper].length, [...props.lower].length))
</script>

<template>
  <div class="artwork" :class="'artwork--' + theme">
    <div class="artwork-inner">
      <span class="artwork-title"><slot name="title" :text="title">{{ title }}</slot></span>
      <div class="artwork-lines" :class="{ 'artwork-lines--wrap': longestLine > 12 }" :style="{ '--line-length': longestLine }">
        <span class="artwork-line"><slot name="upper" :text="upper">{{ upper }}</slot></span>
        <span class="artwork-line"><slot name="lower" :text="lower">{{ lower }}</slot></span>
      </div>
      <span class="artwork-seal" aria-hidden="true">聯</span>
    </div>
  </div>
</template>
