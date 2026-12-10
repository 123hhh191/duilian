<script setup lang="ts">
import { onUnmounted, ref } from 'vue'

const dialog = ref<HTMLDialogElement>()
const url = ref('')
const error = ref('')
const loading = ref(false)
let request: AbortController | undefined

function clear() {
  request?.abort()
  request = undefined
  if (url.value) URL.revokeObjectURL(url.value)
  url.value = ''
  error.value = ''
  loading.value = false
}

async function open(load: (signal: AbortSignal) => Promise<Blob>) {
  clear()
  const controller = new AbortController()
  request = controller
  loading.value = true
  dialog.value?.showModal()
  try {
    const image = await load(controller.signal)
    if (request === controller) url.value = URL.createObjectURL(image)
  } catch (cause) {
    if (request === controller) error.value = cause instanceof Error ? cause.message : '暂时无法预览图片。'
  } finally {
    if (request === controller) loading.value = false
  }
}

function close() {
  dialog.value?.close()
  clear()
}

onUnmounted(clear)
defineExpose({ open, close })
</script>

<template>
  <dialog ref="dialog" class="detail-dialog publish-dialog png-preview" aria-labelledby="png-preview-title" @close="clear">
    <div class="detail-heading">
      <h2 id="png-preview-title">图片预览</h2>
      <button type="button" class="secondary-button" autofocus @click="close">关闭</button>
    </div>
    <p v-if="loading" role="status">正在生成图片</p>
    <p v-else-if="error" role="alert">{{ error }}</p>
    <img v-else-if="url" :src="url" alt="上联居右、下联居左的对联图片预览">
  </dialog>
</template>

<style scoped>
.png-preview { width: min(840px, calc(100% - 32px)); }
.png-preview img { display: block; max-width: 100%; max-height: 72vh; margin: 12px auto 0; object-fit: contain; }
</style>
