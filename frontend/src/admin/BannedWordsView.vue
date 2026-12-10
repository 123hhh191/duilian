<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '../api'

type Word = { id: string; word: string; enabled: boolean; updatedAt: string }
type Page = { items: Word[]; nextCursor: string | null }
const endpoint = '/admin/banned-words'
const page = ref<Page>({ items: [], nextCursor: null })
const keyword = ref('')
const status = ref('')
const applied = ref('')
const editing = ref<string>()
const word = ref('')
const enabled = ref(true)
const busy = ref(false)
const error = ref('')

async function run(action: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try { await action() }
  catch (cause) { error.value = cause instanceof Error ? cause.message : '词库操作失败。' }
  finally { busy.value = false }
}

async function load(cursor?: string) {
  const params = new URLSearchParams(applied.value)
  if (cursor) params.set('cursor', cursor)
  const result = await api<Page>(endpoint + '?' + params.toString())
  page.value = { items: cursor ? [...page.value.items, ...result.items] : result.items, nextCursor: result.nextCursor }
}

function filter() {
  const params = new URLSearchParams()
  if (keyword.value) params.set('keyword', keyword.value)
  if (status.value) params.set('enabled', status.value)
  applied.value = params.toString()
  page.value = { items: [], nextCursor: null }
  return run(load)
}

function edit(item?: Word) {
  editing.value = item?.id
  word.value = item?.word ?? ''
  enabled.value = item?.enabled ?? true
}

function save() {
  return run(async () => {
    const id = editing.value
    await api(id ? endpoint + '/' + id : endpoint, id ? 'PATCH' : 'POST', { word: word.value, enabled: enabled.value })
    edit()
    await load()
  })
}

function toggle(item: Word) {
  return run(async () => {
    await api(endpoint + '/' + item.id, 'PATCH', { enabled: !item.enabled })
    if (editing.value === item.id) enabled.value = !item.enabled
    await load()
  })
}

function remove(item: Word) {
  if (!window.confirm('确认删除词条“' + item.word + '”？')) return
  return run(async () => {
    await api(endpoint + '/' + item.id, 'DELETE')
    if (editing.value === item.id) edit()
    await load()
  })
}

onMounted(() => run(load))
</script>

<template>
  <section aria-labelledby="words-title">
    <h1 id="words-title">违规词配置</h1>
    <form class="word-form" @submit.prevent="save">
      <label>{{ editing ? '编辑词条' : '新增词条' }}<input v-model.trim="word" required></label>
      <label><input v-model="enabled" type="checkbox">启用</label>
      <button class="secondary-button" :disabled="busy">{{ editing ? '保存修改' : '新增' }}</button>
      <button v-if="editing" type="button" class="secondary-button" :disabled="busy" @click="edit()">取消编辑</button>
    </form>
    <form class="word-form" @submit.prevent="filter">
      <label>查找词条<input v-model.trim="keyword" type="search"></label>
      <label>筛选状态<select v-model="status"><option value="">全部</option><option value="true">已启用</option><option value="false">已停用</option></select></label>
      <button class="secondary-button" :disabled="busy">查询</button>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="!page.items.length && !busy && !error">没有符合条件的词条。</p>
    <div v-if="page.items.length" class="admin-table-wrap"><table class="admin-table words">
      <thead><tr><th>词条</th><th>状态</th><th>更新时间</th><th>操作</th></tr></thead>
      <tbody><tr v-for="item in page.items" :key="item.id">
        <td>{{ item.word }}</td><td>{{ item.enabled ? '已启用' : '已停用' }}</td><td>{{ new Date(item.updatedAt).toLocaleString() }}</td>
        <td><button type="button" class="secondary-button" :disabled="busy" @click="edit(item)">编辑</button>
          <button type="button" class="secondary-button" :disabled="busy" @click="toggle(item)">{{ item.enabled ? '停用' : '启用' }}</button>
          <button type="button" class="secondary-button" :disabled="busy" @click="remove(item)">删除</button></td>
      </tr></tbody>
    </table></div>
    <button v-if="page.nextCursor" class="secondary-button" :disabled="busy" @click="run(() => load(page.nextCursor ?? undefined))">加载更多</button>
  </section>
</template>

<style scoped>
.word-form { display: flex; flex-wrap: wrap; align-items: end; gap: .8rem; margin: 1rem 0; }
.word-form label { display: block; }
.word-form input:not([type=checkbox]), select { display: block; padding: .5rem; border: 1px solid var(--edge); border-radius: 5px; }
.words { width: 100%; border-collapse: collapse; }
.words th, .words td { padding: .6rem; text-align: left; border-bottom: 1px solid var(--edge); overflow-wrap: anywhere; }
.words button { margin: .15rem; }
</style>
