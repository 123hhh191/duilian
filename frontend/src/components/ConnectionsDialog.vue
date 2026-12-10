<script setup lang="ts">
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { api } from '../api'
import type { SquarePage, SquareWork } from '../works'
import AuthorAvatar from './AuthorAvatar.vue'

type Kind = 'FOLLOWING' | 'FOLLOWERS'
type Person = Pick<SquareWork['author'], 'id' | 'nickname' | 'loginName' | 'avatarUrl'>
const props = defineProps<{ initial: Kind }>()
const emit = defineEmits<{ close: [] }>()
const dialog = ref<HTMLDialogElement>()
const kind = ref(props.initial)
const labels = { FOLLOWING: '关注', FOLLOWERS: '粉丝' }
const query = ref('')
const items = ref<Person[]>([])
const next = ref<string | null>(null)
const loading = ref(true)
const error = ref('')
let pending: AbortController | undefined

async function load(after?: string) {
  pending?.abort()
  const request = new AbortController()
  pending = request
  loading.value = true
  error.value = ''
  const params = new URLSearchParams({ type: kind.value, query: query.value.trim() })
  if (after) params.set('after', after)
  try {
    const page = await api<SquarePage<Person>>('/profile/connections?' + params, 'GET', undefined, request.signal)
    if (request.signal.aborted) return
    items.value = after ? items.value.concat(page.items) : page.items
    next.value = page.nextCursor
  } catch (cause) {
    if (!request.signal.aborted) error.value = cause instanceof Error ? cause.message : '名单加载失败'
  } finally {
    if (!request.signal.aborted) loading.value = false
  }
}
function switchTo(value: Kind) {
  if (kind.value !== value) { kind.value = value; query.value = '' }
}
watch([kind, query], (_, previous, cleanup) => {
  pending?.abort()
  items.value = []
  next.value = null
  error.value = ''
  loading.value = true
  const timer = window.setTimeout(() => load(), previous && query.value ? 200 : 0)
  cleanup(() => clearTimeout(timer))
}, { immediate: true })
onMounted(() => dialog.value?.showModal())
onUnmounted(() => pending?.abort())
</script>

<template>
  <dialog ref="dialog" class="people-dialog" aria-label="关注与粉丝" @close="emit('close')" @click="($event.target === dialog) && dialog.close()">
    <div class="people-body">
      <header>
        <button v-for="(label,key) in labels" :key="key" type="button" class="selector"
          :aria-pressed="kind === key" @click="switchTo(key)">{{ label }}</button>
        <button class="close" type="button" aria-label="关闭名单" @click="dialog?.close()">×</button>
      </header>
      <div class="search"><input v-model="query" type="search" :aria-label="'搜索' + labels[kind]" :placeholder="kind === 'FOLLOWING' ? '搜索已关注的人' : '搜索粉丝'"></div>
      <div class="people-list" :aria-busy="loading">
        <ul v-if="items.length">
          <li v-for="person in items" :key="person.id">
            <RouterLink class="person-link" :to="{ name: 'author', params: { id: person.id } }">
              <AuthorAvatar :author="person" />
            <div><strong>{{ person.nickname || person.loginName }}</strong><small>联集号 · {{ person.id }}</small></div>
            </RouterLink>
          </li>
        </ul>
        <p v-if="error" role="alert">{{ error }} <button class="quiet-button" @click="load(next ?? undefined)">重试</button></p>
        <p v-else-if="loading" role="status">正在加载…</p>
        <p v-else-if="!items.length">{{ query.trim() ? '没有找到匹配的用户' : kind === 'FOLLOWING' ? '还没有关注任何人' : '还没有粉丝' }}</p>
        <button v-else-if="next" class="secondary-button" @click="load(next)">加载更多</button>
      </div>
    </div>
  </dialog>
</template>

<style scoped>
.people-dialog { margin:auto; padding:0; width:min(560px,90vw); max-height:86vh; border:1px solid var(--edge); border-radius:15px; background:#222224; color:inherit; }
.people-dialog::backdrop { background:#0009; }
.people-body { display:flex; flex-direction:column; height:min(610px,80vh); }
header { position:relative; display:flex; justify-content:center; gap:30px; border-bottom:1px solid var(--edge); }
.selector,.close { border:0; background:none; color:var(--muted); }
.selector { padding:18px 2px 13px; border-bottom:3px solid transparent; font-weight:600; }
.selector[aria-pressed=true] { color:#fff; border-color:var(--accent); }
.close { position:absolute; right:14px; top:10px; font-size:1.5rem; }
.search { padding:16px 20px 8px; }
.search input { padding:10px 16px; width:100%; border:1px solid var(--edge); border-radius:24px; background:#2c2c30; color:inherit; }
.people-list { overflow:auto; padding:0 20px 20px; }
.person-link { display:flex; align-items:center; gap:13px; width:100%; color:inherit; text-decoration:none; }
.person-link:hover strong { color:var(--accent); }
.people-list ul { margin:0; padding:0; list-style:none; }
.people-list li { display:flex; align-items:center; gap:13px; padding:12px 0; }
.people-list .author-avatar { width:44px; height:44px; }
.people-list small { display:block; margin-top:4px; color:var(--muted); }
.people-list p { padding:28px 0; text-align:center; color:var(--muted); }
</style>
