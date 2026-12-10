<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { api, apiPng, type SessionAccount } from '../api'
import { downloadPng } from '../artwork'
import ConnectionsDialog from '../components/ConnectionsDialog.vue'
import GalleryCover from '../components/GalleryCover.vue'
import PngPreview from '../components/PngPreview.vue'
import SquareDetail from '../components/SquareDetail.vue'
import type { SquarePage, SquareWork, Work, WorkPage } from '../works'

const connections = ref<'FOLLOWING' | 'FOLLOWERS'>()
const tabs = [
  { id: 'published', label: '我发布的', empty: '还没有发布对联', action: '去创作', path: '/app/publish' },
  { id: 'liked', label: '点赞', empty: '还没有点赞的对联', action: '逛逛对联广场', path: '/app' },
  { id: 'drafts', label: '我的草稿', empty: '还没有保存草稿', action: '写一副对联', path: '/app/publish' },
] as const
const active = ref<(typeof tabs)[number]>(tabs[0])
const route = useRoute()
const account = computed(() => route.meta.account as SessionAccount)
const works = ref<SquareWork[]>([])
const drafts = ref<Work[]>([])
const next = ref<string | null>(null)
const loading = ref(false)
const error = ref('')
const selected = ref('')
const preview = ref<InstanceType<typeof PngPreview>>()
const deleteError = ref('')
const downloading = ref('')
const downloadError = ref('')
interface ProfileStats {
  following: number
  followers: number
  receivedLikes: number
}
const stats = ref<ProfileStats>()
const statsError = ref(false)
let statsRequest = 0
async function loadStats() {
  const request = ++statsRequest
  statsError.value = false
  try {
    const result = await api<ProfileStats>('/profile/stats')
    if (request === statsRequest) stats.value = result
  } catch {
    if (request === statsRequest) statsError.value = true
  }
}
onMounted(loadStats)
let generation = 0

async function load(cursor?: string) {
  const request = ++generation
  loading.value = true
  error.value = ''
  const params = new URLSearchParams()
  if (cursor) params.set('cursor', cursor)
  try {
    if (active.value.id === 'drafts') {
      params.set('draftsOnly', 'true')
      const page = await api<WorkPage>('/works?' + params)
      if (request !== generation) return
      drafts.value = cursor ? drafts.value.concat(page.items) : page.items
      next.value = page.nextCursor
    } else {
      params.set('feed', active.value.id === 'published' ? 'PUBLISHED' : 'LIKED')
      const page = await api<SquarePage<SquareWork>>('/square/works?' + params)
      if (request !== generation) return
      works.value = cursor ? works.value.concat(page.items) : page.items
      next.value = page.nextCursor
    }
  } catch (cause) {
    if (request === generation) error.value = cause instanceof Error ? cause.message : '作品读取失败'
  } finally {
    if (request === generation) loading.value = false
  }
}

watch(active, () => {
  works.value = []
  drafts.value = []
  next.value = null
  selected.value = ''
  downloadError.value = ''
  deleteError.value = ''
  load()
}, { immediate: true })

function update(work: SquareWork) {
  const index = works.value.findIndex(item => item.id === work.id)
  if (index >= 0) works.value[index] = work
}
function closeDetail() {
  loadStats()
  selected.value = ''
  if (active.value.id === 'liked') works.value = works.value.filter(item => item.likedByMe)
}
const deleting = ref(false)
async function deleteDraft(work: Work) {
  if (deleting.value) return
  const title = work.title || '未命名对联'
  const question = work.publication.visible
    ? '删除《' + title + '》的草稿修改？公开版本将保留。'
    : '确定删除草稿《' + title + '》？'
  if (!window.confirm(question)) return
  deleting.value = true
  deleteError.value = ''
  try {
    await api('/works/' + work.id + '/draft?draftVersion=' + encodeURIComponent(work.draftVersion), 'DELETE')
    if (active.value.id === 'drafts') {
      drafts.value = drafts.value.filter(item => item.id !== work.id)
      await load()
    }
  } catch (cause) {
    deleteError.value = cause instanceof Error ? cause.message : '草稿删除失败'
  } finally {
    deleting.value = false
  }
}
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
</script>

<template>
  <section aria-label="个人主页">
    <header class="identity">
      <div class="portrait" aria-hidden="true">{{ account.loginName.slice(-1) }}</div>
      <div class="identity-text">
        <h1>{{ account.loginName }}</h1>
        <dl class="profile-stats" aria-label="账号统计">
          <div><dt><button class="stat-link" type="button" aria-haspopup="dialog" @click="connections = 'FOLLOWING'">关注</button></dt><dd>{{ stats?.following ?? '—' }}</dd></div>
          <div><dt><button class="stat-link" type="button" aria-haspopup="dialog" @click="connections = 'FOLLOWERS'">粉丝</button></dt><dd>{{ stats?.followers ?? '—' }}</dd></div>
          <div><dt>获赞</dt><dd>{{ stats?.receivedLikes ?? '—' }}</dd></div>
        </dl>
        <p>联集号 · {{ account.id }}</p>
        <p v-if="statsError" role="alert">统计暂时无法更新 <button class="quiet-button" @click="loadStats">重试</button></p>
      </div>
    </header>
    <nav class="collections" aria-label="作品分类">
      <button v-for="tab in tabs" :key="tab.id" type="button" :aria-pressed="active.id === tab.id"
        @click="active = tab">{{ tab.label }}</button>
    </nav>
    <div class="tiles" :aria-busy="loading">
      <article v-for="work in works" :key="work.id">
        <button class="work-button" type="button" @click="selected = work.id">
          <GalleryCover :work="work" />
          <strong>{{ work.title || '未命名对联' }}</strong>
        </button>
        <div class="byline"><span>{{ work.author.loginName }}</span><span :aria-label="work.likeCount + ' 个赞'">♡ {{ work.likeCount }}</span></div>
        <RouterLink v-if="active.id === 'published'" :to="{ name: 'publish', query: { workId: work.id } }">编辑作品</RouterLink>
      </article>
      <article v-for="work in drafts" :key="work.id">
        <RouterLink class="draft-cover" :to="{ name: 'publish', query: { workId: work.id } }"
          :aria-label="'继续编辑《' + (work.title || '未命名对联') + '》'" title="点击继续编辑">
          <GalleryCover :work="work" />
        </RouterLink>
        <strong>{{ work.title || '未命名对联' }}</strong>
        <p v-if="work.description">{{ work.description }}</p>
        <div class="actions">
          <button @click="preview?.open(signal => apiPng('/works/' + work.id + '/preview', 'GET', undefined, signal))">图片预览</button>
          <button :disabled="!!downloading" @click="download(work)">下载 PNG</button>
          <button type="button" class="delete-draft" :disabled="deleting" @click="deleteDraft(work)">删除草稿</button>
        </div>
      </article>
    </div>
    <p v-if="error" role="alert">{{ error }} <button class="secondary-button" @click="load(next ?? undefined)">重试</button></p>
    <p v-if="deleteError && active.id === 'drafts'" role="alert">{{ deleteError }} <button class="quiet-button" @click="load()">刷新草稿</button></p>
    <p v-if="downloadError" role="alert">{{ downloadError }}</p>
    <p v-if="loading" role="status">正在读取作品…</p>
    <div v-else-if="!error && !works.length && !drafts.length && !next" class="blank">
      <span class="paper-mark" aria-hidden="true">聯</span><h2>{{ active.empty }}</h2>
      <RouterLink :to="active.path">{{ active.action }} →</RouterLink>
    </div>
    <button v-if="next && !error" class="secondary-button" :disabled="loading" @click="load(next)">加载更多</button>
    <SquareDetail v-if="selected" :key="selected" :work-id="selected" :actor="account.id" @close="closeDetail" @updated="update" />
    <ConnectionsDialog v-if="connections" :initial="connections" @close="connections = undefined" />
    <PngPreview ref="preview" />
  </section>
</template>

<style scoped>
.draft-cover { display:block; border-radius:5px; }
.draft-cover:hover { filter:brightness(1.05); }
.identity { display:flex; align-items:center; gap:24px; position:relative; isolation:isolate; overflow:hidden; padding:48px 36px; border-radius:16px; background:linear-gradient(110deg,#322722,#322321 58%,#593328); border:1px solid #4e3931; }
.identity::after { content:''; position:absolute; z-index:-1; width:350px; height:350px; border:1px solid #765045; border-radius:50%; right:7%; top:-260px; box-shadow:0 0 0 24px #55362b,0 0 0 25px #70483b,0 0 0 52px #503126,0 0 0 53px #654135; }
.portrait { display:grid; place-items:center; flex:none; width:86px; aspect-ratio:1; border-radius:50%; background:#596559; color:#fff0ce; border:3px solid #dbcbb675; font:600 2.5rem var(--display); }
.identity-text { min-width:0; overflow-wrap:anywhere; }
.identity h1 { font:600 2rem var(--display); margin:0; }
.identity p,.byline,.tiles article p { color:var(--muted); font-size:.86rem; }
.identity p { margin:8px 0 0; }
.profile-stats { display:flex; flex-wrap:wrap; align-items:center; gap:0; margin:12px 0; }
.profile-stats div { display:flex; align-items:baseline; gap:7px; padding:0 18px; border-left:1px solid #624b41; }
.profile-stats div:first-child { border:0; padding-left:0; }
.profile-stats div { position:relative; }
.stat-link { background:none; border:0; color:inherit; padding:0; font:inherit; }
.stat-link::after { content:""; position:absolute; inset:0; }
.profile-stats div:has(.stat-link:hover) { color:var(--accent); text-decoration:underline; }
.profile-stats dt { color:#cbbeb6; font-size:.95rem; }
.profile-stats dd { margin:0; color:#fff3e8; font-size:1.15rem; font-weight:600; font-variant-numeric:tabular-nums; }
.collections { display:flex; gap:32px; border-bottom:1px solid var(--edge); margin:18px 0 24px; }
.collections button { background:none; color:var(--muted); border:0; border-bottom:3px solid transparent; padding:16px 0 13px; font-weight:600; }
.collections button[aria-pressed=true] { color:var(--text,#fff1e6); border-bottom-color:var(--accent); }
.tiles { display:grid; grid-template-columns:repeat(auto-fill,minmax(min(210px,100%),1fr)); gap:24px; }
.tiles article { min-width:0; overflow-wrap:anywhere; }
.tiles strong { display:block; margin:10px 0 4px; }
.byline,.actions { display:flex; gap:12px; align-items:center; }
.byline { justify-content:space-between; margin-bottom:6px; }
.tiles a,.actions button,.blank a { color:var(--accent); }
.actions { flex-wrap:wrap; }
.actions button { background:none; border:0; padding:4px 0; }
.blank { display:grid; justify-items:center; gap:14px; padding:64px 0; }
.blank h2 { margin:0; font-size:1rem; font-weight:500; color:var(--muted); }
.paper-mark { display:grid; place-items:center; width:50px; height:60px; border:1px solid #79554a; color:#bc8a72; border-radius:5px; font:1.65rem var(--display); transform:rotate(-6deg); }
.actions .delete-draft { margin-left:auto; color:#efa294; }
</style>



