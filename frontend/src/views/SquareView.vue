<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api, auth } from '../api'
import CoupletArtwork from '../components/CoupletArtwork.vue'
import SquareDetail from '../components/SquareDetail.vue'
import type { SquarePage, SquareWork } from '../works'

const items = ref<SquareWork[]>([])
const next = ref<string | null>(null)
const selected = ref('')
const actor = ref('')
const loading = ref(true)
const error = ref('')
const query = ref('')
const results = computed(() => {
  const term = query.value.trim().toLowerCase()
  return items.value.filter(work => !term
    || [work.title, work.upperLine, work.lowerLine, work.theme, work.author.loginName]
      .some(text => text?.toLowerCase().includes(term)))
})

async function load(cursor?: string) {
  loading.value = true
  error.value = ''
  try {
    const page = await api<SquarePage<SquareWork>>('/square/works' + (cursor ? '?cursor=' + encodeURIComponent(cursor) : ''))
    const shown = cursor ? new Set(items.value.map(work => work.id)) : new Set()
    items.value = [...(cursor ? items.value : []), ...page.items.filter(work => !shown.has(work.id))]
    next.value = page.nextCursor
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '暂时无法读取广场作品。'
  } finally {
    loading.value = false
  }
}

function update(work: SquareWork) {
  items.value = items.value.map(item => item.id === work.id ? work : item)
}

onMounted(() => {
  load()
  auth.current().then(account => { actor.value = account.id }).catch(() => {})
})
</script>

<template>
  <section class="square" aria-labelledby="square-title">
    <header class="square-heading">
      <h1 id="square-title">对联广场</h1>
      <label class="search-box">
        <span class="search-icon" aria-hidden="true"></span>
        <input v-model="query" type="search" aria-label="筛选已加载的对联" placeholder="筛选已加载的对联">
      </label>
    </header>
    <p v-if="error" role="alert">{{ error }} <button class="secondary-button" type="button" @click="load()">刷新</button></p>
    <div v-if="results.length" class="art-grid">
      <article v-for="work in results" :key="work.id" class="work-card">
        <button type="button" class="work-button" :aria-label="'查看《' + (work.title || '未命名对联') + '》'" @click="selected = work.id">
          <CoupletArtwork :title="work.title || '未命名对联'" :upper="work.upperLine" :lower="work.lowerLine" theme="vermilion" />
          <span class="work-meta"><strong>{{ work.title || '未命名对联' }}</strong><span>{{ work.author.loginName }}</span></span>
        </button>
      </article>
    </div>
    <div v-else-if="!loading && !error" class="empty-state">
      <p>{{ query ? '已加载的作品里没有匹配的对联。' : '广场还没有公开作品。' }}</p>
    </div>
    <button v-if="next" class="secondary-button square-more" type="button" :disabled="loading" @click="load(next ?? undefined)">加载更多</button>
    <p v-if="loading" role="status">正在读取作品</p>
    <SquareDetail v-if="selected" :key="selected" :work-id="selected" :actor="actor" @close="selected = ''" @updated="update" />
  </section>
</template>

<style scoped>
.square-more { margin-top: 16px; }
</style>
