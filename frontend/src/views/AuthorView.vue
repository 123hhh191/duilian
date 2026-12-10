<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api, type SessionAccount } from '../api'
import AuthorAvatar from '../components/AuthorAvatar.vue'
import GalleryCover from '../components/GalleryCover.vue'
import SquareDetail from '../components/SquareDetail.vue'
import type { SquareWork, SquarePage } from '../works'

interface AuthorProfile {
  author: SquareWork['author'] & { followsMe: boolean }
  stats: { following: number; followers: number; receivedLikes: number }
}
const route = useRoute()
const id = String(route.params.id)
const actor = (route.meta.account as SessionAccount).id
const endpoint = '/authors/' + encodeURIComponent(id)
const profile = ref<AuthorProfile>()
const items = ref<SquareWork[]>([])
const next = ref<string | null>(null)
const selected = ref('')
const error = ref('')
const listError = ref('')
const followError = ref('')
const saving = ref(false)
const loading = ref(true)
const controller = new AbortController()
const label = computed(() => {
  const author = profile.value?.author
  if (author?.followedByMe) return author.followsMe ? '互相关注' : '已关注'
  return author?.followsMe ? '回关' : '＋ 关注'
})
async function loadProfile() {
  error.value = ''
  try {
    profile.value = await api<AuthorProfile>(endpoint, 'GET', undefined, controller.signal)
  } catch (cause) { error.value = cause instanceof Error ? cause.message : '主页读取失败' }
}
async function loadWorks(cursor?: string) {
  loading.value = true
  listError.value = ''
  try {
    const page = await api<SquarePage<SquareWork>>(endpoint + '/works' + (cursor ? '?cursor=' + encodeURIComponent(cursor) : ''), 'GET', undefined, controller.signal)
    items.value = cursor ? items.value.concat(page.items) : page.items
    next.value = page.nextCursor
  } catch (cause) { listError.value = cause instanceof Error ? cause.message : '作品读取失败' }
  finally { loading.value = false }
}
async function follow() {
  if (!profile.value || saving.value) return
  saving.value = true
  followError.value = ''
  try {
    const result = await api<{followedByMe: boolean}>(endpoint + '/follow', profile.value.author.followedByMe ? 'DELETE' : 'PUT', undefined, controller.signal)
    profile.value.author.followedByMe = result.followedByMe
    await loadProfile()
  } catch (cause) { followError.value = cause instanceof Error ? cause.message : '关注操作失败' }
  finally { saving.value = false }
}
function updated(work: SquareWork) {
  items.value = items.value.map(row => row.id === work.id ? work : row)
}
function closeDetail() {
  selected.value = ''
  void loadProfile()
}
onMounted(() => { void loadProfile(); void loadWorks() })
onUnmounted(() => controller.abort())
</script>

<template>
  <section aria-label="用户主页">
    <p v-if="error" role="alert">{{ error }} <button class="quiet-button" @click="loadProfile">重试</button></p>
    <template v-if="profile">
      <header class="author-hero">
        <AuthorAvatar :author="profile.author" />
        <div class="identity">
          <h1>{{ profile.author.nickname || profile.author.loginName }}</h1>
          <p>联集号 · {{ profile.author.id }}</p>
          <div class="counts"><span>关注 <b>{{ profile.stats.following }}</b></span><span>粉丝 <b>{{ profile.stats.followers }}</b></span><span>获赞 <b>{{ profile.stats.receivedLikes }}</b></span></div>
        </div>
        <button class="follow-button" :aria-pressed="profile.author.followedByMe" :aria-label="profile.author.followedByMe ? '取消关注' : '关注作者'" :disabled="saving" @click="follow">{{ label }}</button>
      </header>
      <p v-if="followError" role="alert">{{ followError }}</p>
      <h2>公开作品</h2>
      <div class="art-grid">
        <article v-for="work in items" :key="work.id" class="work-card">
          <button class="work-button" @click="selected = work.id"><GalleryCover :work="work" />
            <span class="work-meta"><strong>{{ work.title || '未命名对联' }}</strong><small>♡ {{ work.likeCount }}</small></span>
          </button>
        </article>
      </div>
      <p v-if="listError" role="alert">{{ listError }} <button class="quiet-button" @click="loadWorks(next ?? undefined)">重试</button></p>
      <p v-else-if="loading" role="status">正在读取作品…</p>
      <p v-else-if="!items.length" class="empty-state">这位作者还没有公开作品。</p>
      <button v-else-if="next" class="secondary-button" @click="loadWorks(next)">加载更多</button>
    </template>
    <p v-else-if="!error" role="status">正在读取主页…</p>
    <SquareDetail v-if="selected" :key="selected" :work-id="selected" :actor="actor" @updated="updated" @close="closeDetail" />
  </section>
</template>
<style scoped>
.author-hero { display:flex; align-items:center; gap:26px; padding:38px; border:1px solid #503c33; border-radius:16px; background:linear-gradient(110deg,#322722,#493029); }
.author-hero .author-avatar { width:86px; height:86px; font-size:2rem; }
.identity { flex:1; min-width:0; overflow-wrap:anywhere; }
.identity h1 { font:600 2rem var(--display); margin:0; }
.identity p,.counts { color:var(--muted); }
.identity p { margin:6px 0 12px; }
.counts { display:flex; flex-wrap:wrap; gap:20px; }
.counts b { color:#fff0df; margin-left:4px; }
h2 { font-size:1.15rem; margin:24px 0; }
</style>
