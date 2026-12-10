<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '../api'
import CoupletArtwork from '../components/CoupletArtwork.vue'
import type { Work, WorkPage } from '../works'

const works = ref<Work[]>([])
const next = ref<string | null>(null)
const loading = ref(true)
const error = ref('')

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
    <div v-if="!loading && !error && !works.length" class="empty-state"><p>还没有保存作品。</p></div>
    <div class="profile-list">
      <article v-for="work in works" :key="work.id" class="profile-preview">
        <CoupletArtwork :upper="work.upperLine" :lower="work.lowerLine" theme="vermilion" :title="work.title || '未命名对联'" />
        <p v-if="work.description" class="profile-description">{{ work.description }}</p>
        <RouterLink class="secondary-button" :to="{ name: 'publish', query: { workId: work.id } }">编辑作品</RouterLink>
      </article>
    </div>
    <button v-if="next" type="button" class="secondary-button" :disabled="loading" @click="load(next ?? undefined)">加载更多</button>
    <p v-if="loading" role="status">正在读取作品</p>
  </section>
</template>

<style scoped>
.profile-list { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(230px, 100%), 1fr)); gap: 18px; }
.profile-preview { display: grid; gap: 10px; align-content: start; }
</style>
