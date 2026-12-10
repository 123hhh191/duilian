<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api, apiPng } from '../api'
import { zodiacNames, type AdminTemplate, type ZodiacCode } from '../artwork'
import PngPreview from '../components/PngPreview.vue'

const items = ref<AdminTemplate[]>([])
const files = ref<Partial<Record<ZodiacCode, File>>>({})
const working = ref<ZodiacCode | 'list'>()
const error = ref('')
const status = ref('')
const preview = ref<InstanceType<typeof PngPreview>>()

async function run(code: ZodiacCode | 'list', action: () => Promise<void>) {
  working.value = code
  error.value = ''
  status.value = ''
  try { await action() }
  catch (cause) { error.value = cause instanceof Error ? cause.message : '模板操作失败。' }
  finally { working.value = undefined }
}

function load() {
  return run('list', async () => { items.value = (await api<{ items: AdminTemplate[] }>('/admin/templates')).items })
}

function endpoint(item: AdminTemplate) {
  return '/admin/templates/' + item.zodiacCode
}

function update(saved: AdminTemplate) {
  items.value = items.value.map(item => item.zodiacCode === saved.zodiacCode ? saved : item)
}

function selectFile(code: ZodiacCode, event: Event) {
  files.value[code] = (event.target as HTMLInputElement).files?.[0]
}

function upload(item: AdminTemplate, event: SubmitEvent) {
  const file = files.value[item.zodiacCode]
  if (!file) return
  const form = event.currentTarget as HTMLFormElement
  return run(item.zodiacCode, async () => {
    const data = new FormData()
    data.append('asset', file)
    update(await api<AdminTemplate>(endpoint(item) + '/versions', 'POST', data))
    form.reset()
    delete files.value[item.zodiacCode]
    status.value = zodiacNames[item.zodiacCode] + '模板已上传。'
  })
}

function toggle(item: AdminTemplate) {
  return run(item.zodiacCode, async () => {
    const saved = await api<AdminTemplate>(endpoint(item), 'PATCH', { enabled: !item.enabled })
    update(saved)
    status.value = zodiacNames[item.zodiacCode] + (saved.enabled ? '模板已启用。' : '模板已停用。')
  })
}

function previewTemplate(item: AdminTemplate) {
  preview.value?.open(signal => apiPng(endpoint(item) + '/versions/' + item.currentVersionId + '/preview', 'POST', undefined, signal))
}

onMounted(load)
</script>

<template>
  <section aria-labelledby="templates-heading">
    <h1 id="templates-heading">生肖模板</h1>
    <p>上传 1800 × 1500 像素、8 MB 以内的 PNG。替换底图会生成新版本。</p>
    <p v-if="working === 'list'" role="status">正在读取模板</p>
    <p v-if="error" role="alert">{{ error }}
      <button v-if="!items.length" type="button" class="secondary-button" @click="load">重试</button>
    </p>
    <p v-if="status" role="status">{{ status }}</p>
    <div class="template-list">
      <article v-for="item in items" :key="item.zodiacCode" class="panel template-slot">
        <h2>{{ zodiacNames[item.zodiacCode] }}</h2>
        <p v-if="item.currentVersionId">{{ item.enabled ? '已启用' : '未启用' }} · 版本 {{ item.currentVersionId }}</p>
        <p v-else>待上传</p>
        <form @submit.prevent="upload(item, $event)">
          <label :for="'asset-' + item.zodiacCode">{{ zodiacNames[item.zodiacCode] }}模板底图</label>
          <input :id="'asset-' + item.zodiacCode" type="file" accept="image/png,.png" :disabled="!!working"
            @change="selectFile(item.zodiacCode, $event)">
          <button class="secondary-button" :disabled="!!working || !files[item.zodiacCode]">
            {{ item.currentVersionId ? '替换底图' : '上传底图' }}
          </button>
        </form>
        <div v-if="item.currentVersionId" class="template-actions">
          <button type="button" class="secondary-button" :disabled="!!working" @click="previewTemplate(item)">预览</button>
          <button type="button" class="secondary-button" :disabled="!!working" @click="toggle(item)">{{ item.enabled ? '停用' : '启用' }}</button>
        </div>
      </article>
    </div>
    <PngPreview ref="preview" />
  </section>
</template>

<style scoped>
.template-list { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(270px, 100%), 1fr)); gap: 14px; }
.template-slot { display: grid; align-content: start; gap: 8px; padding: 14px; }
.template-slot h2, .template-slot p { margin: 0; }
.template-slot form { display: grid; justify-items: start; gap: 7px; }
.template-slot input { max-width: 100%; }
.template-actions { display: flex; flex-wrap: wrap; gap: 8px; }
</style>
