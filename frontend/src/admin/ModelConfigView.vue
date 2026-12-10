<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { api } from '../api'

type ModelConfig = { id: string; configKey: string; versionNo: number; modelName: string; active: boolean;
  credentialConfigured: boolean; settings: { maxTokens?: number } | null }
type ModelPage = { items: ModelConfig[]; nextCursor: string | null; activeConfigId: string | null }
const page = ref<ModelPage>({ items: [], nextCursor: null, activeConfigId: null })
type CredentialSource = 'ADMIN' | 'ERROR' | 'NONE'
const source = ref<CredentialSource>()
const sourceLabels = { ADMIN: '管理端设置', ERROR: '凭据读取失败，请恢复主密钥或重新配置', NONE: '未配置' }
const secret = ref('')
const notice = ref('')
async function loadSource() {
  source.value = (await api<{ source: CredentialSource }>('/admin/model-configs/credential')).source
}

async function updateCredential(clear = false) {
  if (clear && !window.confirm('清除管理端保存的 API Key？创作和模型审核将暂停，直到重新配置。')) return
  await run(async () => {
    await api('/admin/model-configs/credential', clear ? 'DELETE' : 'PUT', clear ? undefined : { apiKey: secret.value })
    secret.value = ''
    notice.value = clear ? '已清除管理端密钥。' : 'API Key 已保存，下次模型请求生效。'
    await Promise.all([loadSource(), load()])
  })
}
const key = ref('deepseek')
const maxTokens = ref(1200)
const editing = ref<ModelConfig>()
const busy = ref(false)
const error = ref('')

async function run(action: () => Promise<void>) {
  notice.value = ''
  error.value = ''
  busy.value = true
  try { await action() }
  catch (cause) { error.value = cause instanceof Error ? cause.message : '模型配置操作失败。' }
  finally { busy.value = false }
}

async function load(cursor?: string) {
  const result = await api<ModelPage>('/admin/model-configs' + (cursor ? '?cursor=' + encodeURIComponent(cursor) : ''))
  page.value = { ...result, items: cursor ? [...page.value.items, ...result.items] : result.items }
}

function save() {
  return run(async () => {
    const settings = { maxTokens: maxTokens.value }
    if (editing.value) {
      await api('/admin/model-configs/' + editing.value.id, 'PATCH', { settings })
      editing.value = undefined
    } else {
      await api('/admin/model-configs', 'POST', { configKey: key.value,
        provider: 'DEEPSEEK', modelName: 'deepseek-flash', endpoint: 'https://api.deepseek.com/chat/completions', settings })
    }
    await load()
  })
}

function activate(id?: string) {
  return run(async () => {
    await api('/admin/model-configs/active', id ? 'PUT' : 'DELETE', id ? { configId: id } : undefined)
    await load()
  })
}

function edit(config: ModelConfig) {
  editing.value = config
  maxTokens.value = config.settings?.maxTokens ?? 1200
}

onMounted(() => run(async () => { await Promise.all([loadSource(), load()]) }))
</script>

<template>
  <section aria-labelledby="models-heading">
    <h1 id="models-heading">大模型配置</h1>
    <form class="model-form" @submit.prevent="updateCredential()">
      <label>DeepSeek API Key<input v-model.trim="secret" type="password" maxlength="1024" autocomplete="new-password" spellcheck="false" placeholder="输入新的 API Key"></label>
      <button class="secondary-button" :disabled="busy || !secret">保存密钥</button>
      <button v-if="source === 'ADMIN' || source === 'ERROR'" type="button" class="secondary-button" :disabled="busy" @click="updateCredential(true)">清除管理端密钥</button>
      <p v-if="source">当前凭据来源：{{ sourceLabels[source] }} · 所有 DeepSeek 配置共用</p>
    </form>
    <p v-if="notice" role="status">{{ notice }}</p>
    <form class="model-form" @submit.prevent="save">
      <label v-if="!editing">配置键<input v-model.trim="key" required maxlength="100"></label>
      <p v-else>基于 {{ editing.configKey }} v{{ editing.versionNo }} 建立新版本</p>
      <label>最大生成 Token<input v-model.number="maxTokens" type="number" min="256" max="4096" required></label>
      <button class="secondary-button" :disabled="busy">{{ editing ? '保存新版本' : '创建 DeepSeek 配置' }}</button>
      <button v-if="editing" type="button" class="secondary-button" @click="editing = undefined">取消编辑</button>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="!page.items.length && !busy && !error">还没有模型配置。</p>
    <div v-else-if="page.items.length" class="admin-table-wrap"><table class="admin-table model-list">
      <thead><tr><th>配置</th><th>模型</th><th>凭据</th><th>状态</th><th>操作</th></tr></thead>
      <tbody><tr v-for="item in page.items" :key="item.id">
        <td>{{ item.configKey }} v{{ item.versionNo }}</td><td>{{ item.modelName }}</td>
        <td>{{ item.credentialConfigured ? '已配置' : '未配置' }}</td><td>{{ item.active ? '已启用' : '未启用' }}</td>
        <td>
          <button type="button" class="secondary-button" :disabled="busy" @click="edit(item)">编辑</button>
          <button type="button" class="secondary-button" :disabled="busy || (!item.active && !item.credentialConfigured)" @click="activate(item.active ? undefined : item.id)">
            {{ item.active ? '停用' : '启用' }}
          </button>
        </td>
      </tr></tbody>
    </table></div>
    <button v-if="page.nextCursor" type="button" class="secondary-button" :disabled="busy" @click="run(() => load(page.nextCursor ?? undefined))">加载更多</button>
  </section>
</template>

<style scoped>
.model-form { display: flex; flex-wrap: wrap; align-items: end; gap: 12px; margin-bottom: 20px; }
.model-form label { display: grid; gap: 5px; }
.model-form input { padding: 8px; border: 1px solid var(--edge); border-radius: 5px; }
.model-list { width: 100%; border-collapse: collapse; margin-bottom: 12px; }
.model-list th, .model-list td { padding: 10px; text-align: left; border-bottom: 1px solid var(--edge); }
.model-list td button + button { margin-left: 6px; }
</style>
