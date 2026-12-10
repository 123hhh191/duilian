<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { api, type SessionAccount } from '../api'
import AuthorAvatar from '../components/AuthorAvatar.vue'
import GalleryCover from '../components/GalleryCover.vue'
import SquareDetail from '../components/SquareDetail.vue'
import type { SquarePage, SquareWork } from '../works'

const items = ref<SquareWork[]>([])
const next = ref<string | null>(null)
const selected = ref('')
const route = useRoute()
const actor = computed(() => (route.meta.account as SessionAccount).id)
const loading = ref(true)
const error = ref('')
const query = ref('')
const groups = [
  { key: 'sort', title: '排序依据', options: ['综合','最新','最多点赞','最多评论'] },
  { key: 'category', title: '作品题材', options: ['不限','节庆民俗','山水四时','日常人情','读书修身','咏物寄意','其他'] },
  { key: 'animal', title: '十二生肖', options: ['不限', ...'鼠牛虎兔龙蛇马羊猴鸡狗猪'] },
  { key: 'form', title: '联文格式', options: ['不限','四言','五言','六言','七言','其他单句','多分句'] },
  { key: 'meaning', title: '作品内涵', options: ['不限','祈福纳吉','团圆思亲','明志自勉','赞美颂扬','闲适寄情','哲理感悟','诙谐讽喻','其他'] },
] as const
type Key = typeof groups[number]['key']
const defaults: Record<Key,string> = { sort:'综合', category:'不限', animal:'不限', form:'不限', meaning:'不限' }
const filters = ref({...defaults})
const active = computed(() => groups.filter(g => filters.value[g.key] !== defaults[g.key]).length)
const sortValues: Record<string,string> = { 综合:'TOP', 最新:'LATEST', 最多点赞:'LIKES', 最多评论:'COMMENTS' }
const panel = ref<HTMLElement>()
const trigger = ref<HTMLButtonElement>()
const expanded = ref(false)
let pending: AbortController | undefined

function positionPanel() {
  if (!panel.value || !trigger.value) return
  const bounds = trigger.value.getBoundingClientRect()
  const width = Math.min(540, window.innerWidth - 24)
  panel.value.style.width = width + 'px'
  panel.value.style.left = Math.max(12, Math.min(window.innerWidth - width - 12, bounds.right - width)) + 'px'
  const top = Math.max(12, Math.min(bounds.bottom + 8, window.innerHeight - 300))
  panel.value.style.top = top + 'px'
  panel.value.style.maxHeight = Math.max(160, window.innerHeight - top - 12) + 'px'
}
function togglePanel() {
  positionPanel()
  panel.value?.togglePopover()
}
function reloadFilters() {
  items.value = []
  next.value = null
  void load()
}
function choose(key: Key, value: string) {
  if (filters.value[key] === value) return
  filters.value[key] = value
  reloadFilters()
}
function reset() {
  filters.value = {...defaults}
  reloadFilters()
}
watch(() => query.value.trim(), (_, __, cleanup) => {
  pending?.abort()
  items.value = []
  next.value = null
  error.value = ''
  loading.value = true
  const timer = window.setTimeout(() => load(), 220)
  cleanup(() => clearTimeout(timer))
})

async function load(cursor?: string) {
  pending?.abort()
  const request = new AbortController()
  pending = request
  loading.value = true
  error.value = ''
  try {
    const params = new URLSearchParams()
    if (query.value.trim()) params.set('query', query.value.trim())
    params.set('sort', sortValues[filters.value.sort])
    for (const {key} of groups) if (key !== 'sort' && filters.value[key] !== '不限') params.set(key, filters.value[key])
    if (cursor) params.set('cursor', cursor)
    const page = await api<SquarePage<SquareWork>>('/square/works?' + params, 'GET', undefined, request.signal)
    if (request.signal.aborted) return
    const shown = cursor ? new Set(items.value.map(work => work.id)) : new Set()
    items.value = [...(cursor ? items.value : []), ...page.items.filter(work => !shown.has(work.id))]
    next.value = page.nextCursor
  } catch (cause) {
    if (!request.signal.aborted) error.value = cause instanceof Error ? cause.message : '暂时无法读取广场作品。'
  } finally {
    if (!request.signal.aborted) loading.value = false
  }
}

const now = ref(Date.now())
let clock: number
const fullTime = new Intl.DateTimeFormat('zh-CN', {dateStyle:'medium', timeStyle:'short'})
function publishedLabel(value: string) {
  const date = new Date(value)
  const minutes = Math.max(0, Math.floor((now.value - date.getTime()) / 60000))
  if (minutes < 1) return '刚刚'
  if (minutes < 60) return minutes + '分钟前'
  if (minutes < 1440) return Math.floor(minutes / 60) + '小时前'
  if (minutes < 10080) return Math.floor(minutes / 1440) + '天前'
  return date.toLocaleDateString('zh-CN')
}
const liking = ref(new Set<string>())
const likeError = ref('')
async function toggleLike(work: SquareWork) {
  if (liking.value.has(work.id)) return
  liking.value.add(work.id)
  likeError.value = ''
  try {
    const result = await api<Pick<SquareWork,'likedByMe'|'likeCount'>>('/square/works/' + work.id + '/like',
      work.likedByMe ? 'DELETE' : 'PUT')
    items.value = items.value.map(item => item.id === work.id ? {...item,...result} : item)
  } catch (cause) { likeError.value = cause instanceof Error ? cause.message : '点赞失败，请重试。' }
  finally { liking.value.delete(work.id) }
}

function update(work: SquareWork) {
  items.value = items.value.map(item => {
    if (item.id === work.id) return work
    return item.author.id === work.author.id ? { ...item, author: work.author } : item
  })
}

onMounted(() => { clock = window.setInterval(() => { now.value = Date.now() }, 60000); void load(); window.addEventListener('resize', positionPanel); window.addEventListener('scroll', positionPanel) })
onUnmounted(() => { window.clearInterval(clock); pending?.abort(); window.removeEventListener('resize', positionPanel); window.removeEventListener('scroll', positionPanel) })
</script>

<template>
  <section class="square" aria-labelledby="square-title">
    <header class="square-heading">
      <h1 id="square-title">对联广场</h1>
      <div class="square-tools">
      <label class="search-box">
        <span class="search-icon" aria-hidden="true"></span>
        <input v-model="query" type="search" aria-label="搜索作品标题、联文或作者" placeholder="搜索作品标题、联文或作者">
      </label>
      <button ref="trigger" class="filter-trigger" :aria-expanded="expanded" aria-controls="square-filter"
        @click="togglePanel">筛选<span v-if="active"> · {{ active }}</span><i aria-hidden="true"></i></button>
      <section id="square-filter" ref="panel" popover="auto" class="filter-panel" aria-label="广场筛选"
        @toggle="expanded = panel?.matches(':popover-open') ?? false">
        <fieldset v-for="group in groups" :key="group.key">
          <legend>{{ group.title }}</legend>
          <button v-for="value in group.options" :key="value" type="button" :aria-pressed="filters[group.key] === value"
            @click="choose(group.key, value)">{{ value }}</button>
        </fieldset>
        <footer><button type="button" @click="reset">重置</button>
          <button type="button" @click="panel?.hidePopover(); trigger?.focus()">收起</button></footer>
      </section>
      </div>
    </header>
    <p v-if="error" role="alert">{{ error }} <button class="secondary-button" type="button" @click="load()">刷新</button></p>
    <p v-if="likeError" role="alert">{{ likeError }}</p>
    <div v-if="items.length" class="art-grid">
      <article v-for="work in items" :key="work.id" class="work-card">
        <button type="button" class="work-button" :aria-label="'查看《' + (work.title || '未命名对联') + '》'" @click="selected = work.id">
          <GalleryCover :work="work" />
          <span class="work-meta"><strong>{{ work.title || '未命名对联' }}</strong><small v-if="work.squareCategory">{{ work.squareCategory }}</small></span>
        </button>
        <div class="card-byline">
          <RouterLink class="author-entry" :to="{ name: 'author', params: { id: work.author.id } }">
          <AuthorAvatar :author="work.author" />
          <div class="byline-text"><span>{{ work.author.nickname || work.author.loginName }}</span>
            <time :datetime="work.publishedAt" :title="fullTime.format(new Date(work.publishedAt))">{{ publishedLabel(work.publishedAt) }}</time>
          </div>
          </RouterLink>
          <button type="button" class="card-like" :aria-label="(work.likedByMe ? '取消点赞' : '点赞') + '，' + work.likeCount + '个赞'"
            :aria-pressed="work.likedByMe" :disabled="liking.has(work.id)" @click="toggleLike(work)">
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path d="M12 20.5 3.9 12.4C-1 7.2 6.7 0 12 6.8 17.3 0 25 7.2 20.1 12.4Z"/></svg>
            {{ work.likeCount }}
          </button>
        </div>
      </article>
    </div>
    <div v-else-if="!loading && !error" class="empty-state">
      <p>{{ query.trim() ? '没有找到匹配的对联。' : active ? '没有符合当前筛选条件的作品。' : '广场还没有公开作品。' }}</p>
    </div>
    <button v-if="next" class="secondary-button square-more" type="button" :disabled="loading" @click="load(next ?? undefined)">加载更多</button>
    <p v-if="loading" role="status">正在读取作品</p>
    <SquareDetail v-if="selected" :key="selected" :work-id="selected" :actor="actor" @close="selected = ''" @updated="update" />
  </section>
</template>

<style scoped>
.work-meta { display:flex; align-items:baseline; justify-content:space-between; }
.work-meta small,.byline-text time { font-size:.76rem; color:var(--muted); }
.card-byline { display:flex; align-items:center; gap:8px; padding:6px 2px; }
.byline-text { display:grid; min-width:0; gap:2px; font-size:.85rem; }
.byline-text span { overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.card-like { display:flex; align-items:center; gap:5px; margin-left:auto; min-height:38px; border:0; background:transparent; color:var(--muted); }
.card-like svg { fill:none; stroke:currentColor; stroke-width:1.6; }
.card-like[aria-pressed=true] { color:#efa78f; }
.card-like[aria-pressed=true] svg { fill:currentColor; }
.square-more { margin-top: 16px; }
.square-tools { display: grid; gap: 8px; width: min(100%,360px); justify-items: end; }
.square-tools .search-box { width: 100%; }
.filter-trigger, .filter-panel button { border: 0; color: inherit; background: #302f2c; padding: 7px 12px; border-radius: 6px; }
.filter-trigger { border-radius: 20px; display: inline-flex; align-items: center; gap: 7px; }
.filter-trigger i { width: 14px; height: 12px; background: linear-gradient(currentColor,currentColor) center top/14px 1px,
  linear-gradient(currentColor,currentColor) center center/9px 1px, linear-gradient(currentColor,currentColor) center bottom/4px 1px; background-repeat: no-repeat; }
.filter-panel { position: fixed; inset:auto; margin:0; padding:16px 18px 0; overflow:auto; overscroll-behavior:contain;
  border:1px solid #46423e; background:#201f1e; color:#eee9e1; border-radius:12px; box-shadow:0 16px 50px #0008; }
.filter-panel fieldset { border:0; padding:0; margin:0 0 14px; }
.filter-panel legend { padding:0; margin-bottom:6px; font-weight:600; }
.filter-panel fieldset button { margin:2px 5px 2px 0; min-width:46px; }
.filter-panel button[aria-pressed=true] { color:#ffd0b3; background:#59372e; }
.filter-panel footer { position:sticky; bottom:0; display:flex; justify-content:space-between; padding:9px 0; border-top:1px solid var(--edge); background:#201f1e; }
</style>
