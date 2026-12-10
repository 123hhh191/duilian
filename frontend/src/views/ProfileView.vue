<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api, apiPng } from '../api'
import { downloadPng } from '../artwork'
import CoupletArtwork from '../components/CoupletArtwork.vue'
import PngPreview from '../components/PngPreview.vue'
import type { Work, WorkPage } from '../works'

const works = ref<Work[]>([])
const next = ref<string | null>(null)
const loading = ref(true)
const error = ref('')
const preview = ref<InstanceType<typeof PngPreview>>()
const downloading = ref('')
const downloadError = ref('')

async function download(work: Work) {
  downloading.value = work.id
  downloadError.value = ''
  try {
    downloadPng(await apiPng('/works/' + work.id + '/png'), 'couplet-' + work.id + '.png')
  } catch (cause) {
    downloadError.value = cause instanceof Error ? cause.message : '暂时无法下载图片。'
  } finally {
    downloading.value = ''
  }
}

async function load(cursor?: string) {
  loading.value = true
  error.value = ''
  try {
    const page = await api<WorkPage>('/works' + (cursor ? '?cursor=' + encodeURIComponent(cursor) : ''))
    works.value = cursor ? [...works.value, ...page.items] : page.items
    next.value = page.nextCursor
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '无法读取草稿。'
  } finally {
    loading.value = false
  }
}

onMounted(() => load())
</script>

<template>
  <section aria-labelledby="profile-title">
    <header class="page-heading">
      <h1 id="profile-title">我</h1>
    </header>
    <div class="profile-heading"><h2>我的作品</h2><RouterLink class="secondary-button" to="/app/publish">开始创作</RouterLink></div>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="downloadError" role="alert">{{ downloadError }}</p>
    <div v-if="!loading && !error && !works.length" class="empty-state"><p>还没有保存作品。</p></div>
    <div class="profile-list">
      <article v-for="work in works" :key="work.id" class="profile-preview">
        <CoupletArtwork :upper="work.upperLine" :lower="work.lowerLine" theme="vermilion" :title="work.title || '未命名对联'" />
        <p>{{ work.publication.visible ? '已发布' : '未公开' }}</p>
        <p v-if="work.description" class="profile-description">{{ work.description }}</p>
        <div class="profile-actions">
          <RouterLink class="secondary-button" :to="{ name: 'publish', query: { workId: work.id } }">编辑作品</RouterLink>
          <button type="button" class="secondary-button" @click="preview?.open(signal => apiPng('/works/' + work.id + '/preview', 'GET', undefined, signal))">图片预览</button>
          <button type="button" class="secondary-button" :disabled="!!downloading" @click="download(work)">下载 PNG</button>
        </div>
      </article>
    </div>
    <button v-if="next" type="button" class="secondary-button" :disabled="loading" @click="load(next ?? undefined)">加载更多</button>
    <p v-if="loading" role="status">正在读取作品</p>
    <PngPreview ref="preview" />
  </section>
</template>

<style scoped>
.profile-list { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(230px, 100%), 1fr)); gap: 18px; }
.profile-preview { display: grid; gap: 10px; align-content: start; }
.profile-actions { display: flex; flex-wrap: wrap; gap: 8px; }
</style>
