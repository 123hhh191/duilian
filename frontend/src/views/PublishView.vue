<script setup lang="ts">
import { computed, nextTick, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import CoupletArtwork from '../components/CoupletArtwork.vue'
import { readDraft, themes, type CoupletDraft } from '../couplets'
import { api } from '../api'
import type { RhymeStandard, Work } from '../works'

const route = useRoute()
const router = useRouter()
const blankDraft = (): CoupletDraft => ({ title: '', upper: '', lower: '', description: '', theme: 'vermilion' })
const draft = ref<CoupletDraft>(blankDraft())
const savedWork = ref<Work>()
const workLoading = ref(false)
const saving = ref(false)
const topic = ref('')
const keywords = ref('')
const rhymeStandard = ref<RhymeStandard>('PINGSHUI')
const coupletType = ref<'NORMAL' | 'WUQING'>('NORMAL')
const legacyDraft = ref(readDraft())
type GeneratedCouplet = { upperLine: string; lowerLine: string }
type Appreciation = { theme: string; imagery: string; technique: string }
type Job<T> = { status: 'PENDING' | 'RUNNING' | 'SUCCEEDED' | 'FAILED'; result: T | null; failure: { detail: string } | null }
const generated = ref<GeneratedCouplet[]>([])
const keywordLoading = ref(false)
const keywordError = ref('')
let keywordRequest: AbortController | undefined
const ready = computed(() => !!draft.value.upper.trim() && !!draft.value.lower.trim())
const themePickerOpen = ref(false)
const themeName = computed(() => themes.find(({ id }) => id === draft.value.theme)?.name)
const message = ref('')

const fields = {
  title: { label: '作品标题', placeholder: '给这副对联取个名字', limit: 20, rows: 1 },
  upper: { label: '上联', placeholder: '输入上联', limit: 32, rows: 3 },
  lower: { label: '下联', placeholder: '输入下联', limit: 32, rows: 3 },
  description: { label: '作品介绍', placeholder: '写下创作背景、主题或寓意', limit: 300, rows: 6 },
} as const
type Field = keyof typeof fields
const activeField = ref<Field>('title')
const fieldValue = ref('')
const editDialog = ref<HTMLDialogElement | null>(null)
const editInput = ref<HTMLInputElement | HTMLTextAreaElement | null>(null)
const fieldDetails = computed(() => fields[activeField.value])

const aiModes = [
  { id: 'complete', label: '补齐下联', hint: '先填写上联，AI 将为原上联生成下联。' },
  { id: 'title', label: '生成标题', hint: '根据已有联文起一个标题。' },
  { id: 'expand', label: '扩写对联', hint: '根据现有联文提供「增加字数」和「丰富表达」两类建议。' },
  { id: 'analyze', label: '赏析对联', hint: '解读本联的主题、意象和表达手法。' },
] as const
const visibleAiModes = aiModes.filter(mode => mode.id !== 'title' || import.meta.env.DEV)
type AiMode = typeof aiModes[number]['id']
type Suggestion = { group?: string; title?: string; upper?: string; lower?: string }
const aiMode = ref<AiMode>('complete')
const selectedMode = computed(() => aiModes.find(({ id }) => id === aiMode.value) ?? aiModes[0])
const aiDialog = ref<HTMLDialogElement | null>(null)
const aiLoading = ref(false)
const aiError = ref('')
const suggestions = ref<Suggestion[]>([])
const appreciation = ref<Appreciation>()
let aiRequest: AbortController | undefined

async function edit(field: Field) {
  activeField.value = field
  fieldValue.value = draft.value[field]
  editDialog.value?.showModal()
  await nextTick()
  editInput.value?.focus()
}

function applyEdit() {
  draft.value[activeField.value] = fieldValue.value.trim()
  message.value = ''
  editDialog.value?.close()
}

async function saveDraft() {
  if (!ready.value || workLoading.value) return
  saving.value = true
  try {
    const previous = savedWork.value
    const saved = await api<Work>(previous ? '/works/' + previous.id : '/works', previous ? 'PUT' : 'POST', {
      upperLine: draft.value.upper, lowerLine: draft.value.lower, title: draft.value.title || null,
      description: draft.value.description || null, theme: topic.value || null, rhymeStandard: rhymeStandard.value,
      ...(previous ? { draftVersion: previous.draftVersion } : {}),
    })
    savedWork.value = saved
    if (!previous) await router.replace({ query: { workId: saved.id } })
    message.value = '已保存到我的作品。'
  } catch (cause) {
    message.value = cause instanceof Error ? cause.message : '保存失败，请稍后重试。'
  } finally {
    saving.value = false
  }
}

watch(() => route.query.workId, async (id, previous, onCleanup) => {
  if (id === savedWork.value?.id) return
  savedWork.value = undefined
  draft.value = blankDraft()
  message.value = ''
  topic.value = ''
  rhymeStandard.value = 'PINGSHUI'
  workLoading.value = false
  if (typeof id !== 'string') return
  let active = true
  onCleanup(() => { active = false })
  workLoading.value = true
  try {
    const work = await api<Work>('/works/' + encodeURIComponent(id))
    if (!active) return
    savedWork.value = work
    draft.value = { ...blankDraft(), title: work.title || '', description: work.description || '', upper: work.upperLine, lower: work.lowerLine }
    topic.value = work.theme || ''
    rhymeStandard.value = work.rhymeStandard
  } catch (cause) {
    if (active) message.value = cause instanceof Error ? cause.message : '暂时无法读取作品。'
  } finally {
    if (active) workLoading.value = false
  }
}, { immediate: true })

async function generateKeywords() {
  const tokens = keywords.value.split(/[\s,，、]+/).filter(Boolean)
  if (!tokens.length) return
  keywordRequest?.abort()
  const request = new AbortController()
  keywordRequest = request
  keywordError.value = ''
  generated.value = []
  keywordLoading.value = true
  try {
    const result = await creation<{ couplets: GeneratedCouplet[] }>({
      mode: 'KEYWORDS', keywords: tokens, ...(topic.value ? { theme: topic.value } : {}),
      rhymeStandard: rhymeStandard.value, coupletType: coupletType.value,
    }, request.signal)
    if (!request.signal.aborted) generated.value = result.couplets
  } catch (cause) {
    if (!request.signal.aborted) keywordError.value = cause instanceof Error ? cause.message : '生成失败。'
  } finally {
    if (keywordRequest === request) keywordLoading.value = false
  }
}

async function creation<T>(body: unknown, signal: AbortSignal): Promise<T> {
  const task = await api<{ jobId: string }>('/creation/jobs', 'POST', body, signal)
  for (let attempt = 0; attempt < 180; attempt++) {
    signal.throwIfAborted()
    const job = await api<Job<T>>('/creation/jobs/' + task.jobId, 'GET', undefined, signal)
    if (job.status === 'SUCCEEDED' && job.result) return job.result
    if (job.status === 'FAILED') throw new Error(job.failure?.detail || '生成失败。')
    await new Promise(resolve => window.setTimeout(resolve, 1500))
  }
  throw new Error('任务尚未完成，请稍后重试。')
}

function canRunAi() {
  if (aiMode.value === 'analyze') return ready.value
  return aiMode.value === 'title'
    ? !!(draft.value.upper.trim() || draft.value.lower.trim())
    : !!draft.value.upper.trim()
}

async function generateSuggestion() {
  aiError.value = ''
  suggestions.value = []
  appreciation.value = undefined
  aiDialog.value?.showModal()
  if (!canRunAi()) {
    aiError.value = aiMode.value === 'title' ? '请先填写上联或下联。' : aiMode.value === 'analyze' ? '请先填写完整的上下联。' : '请先填写上联。'
    return
  }

  const request = new AbortController()
  aiRequest?.abort()
  aiRequest = request
  aiLoading.value = true
  try {
    const mode = aiMode.value
    const top = draft.value.upper
    const bottom = draft.value.lower
    const rules = { rhymeStandard: rhymeStandard.value, coupletType: coupletType.value }
    if (mode === 'complete') {
      const result = await creation<{ couplets: GeneratedCouplet[] }>({ mode: 'CONTINUE', upperLine: top, ...rules }, request.signal)
      if (!request.signal.aborted) suggestions.value = result.couplets.map(couplet => ({ lower: couplet.lowerLine }))
      return
    }
    if (mode === 'expand') {
      const result = await creation<{ groups: { longer: GeneratedCouplet[]; richer: GeneratedCouplet[] } }>({
        mode: 'EXPAND', upperLine: top, ...(bottom.trim() ? { lowerLine: bottom } : {}), ...rules,
      }, request.signal)
      if (!request.signal.aborted) suggestions.value = [
        ...result.groups.longer.map(couplet => ({ group: '增加字数', upper: couplet.upperLine, lower: couplet.lowerLine })),
        ...result.groups.richer.map(couplet => ({ group: '丰富表达', upper: couplet.upperLine, lower: couplet.lowerLine })),
      ]
      return
    }
    if (mode === 'analyze') {
      const result = await creation<Appreciation>({ mode: 'ANALYZE', upperLine: top, lowerLine: bottom }, request.signal)
      if (!request.signal.aborted) appreciation.value = result
      return
    }
    const response = await fetch('/api/v1/creation/suggestions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      signal: request.signal,
      body: JSON.stringify({
        mode: aiMode.value,
        title: draft.value.title,
        upper: draft.value.upper,
        lower: draft.value.lower,
        description: draft.value.description,
      }),
    })
    if (response.status === 404 || response.status === 405) {
      throw new Error('当前后端尚未启用 AI 创作服务。')
    }
    const result: { suggestions?: Suggestion[]; detail?: string } = await response.json()
    if (!response.ok) throw new Error(result.detail || 'AI 服务暂不可用，请稍后重试。')
    if (!result.suggestions?.length) throw new Error('没有收到 AI 建议，请重试。')
    if (!request.signal.aborted) suggestions.value = result.suggestions
  } catch (error) {
    if (!request.signal.aborted) {
      aiError.value = error instanceof Error && !(error instanceof TypeError || error instanceof SyntaxError)
        ? error.message
        : 'AI 服务暂不可用，请稍后重试。'
    }
  } finally {
    if (aiRequest === request) {
      aiRequest = undefined
      aiLoading.value = false
    }
  }
}

function closeAi() {
  aiRequest?.abort()
  aiRequest = undefined
  aiLoading.value = false
}

function useSuggestion(suggestion: Suggestion) {
  if (typeof suggestion.title === 'string') draft.value.title = suggestion.title
  if (typeof suggestion.upper === 'string') draft.value.upper = suggestion.upper
  if (typeof suggestion.lower === 'string') draft.value.lower = suggestion.lower
  message.value = ''
  aiDialog.value?.close()
}

onUnmounted(() => { closeAi(); keywordRequest?.abort() })
</script>

<template>
  <section class="publish-page" aria-labelledby="publish-title">
    <header class="page-heading">
      <h1 id="publish-title">{{ savedWork ? '编辑作品' : '发布' }}</h1>
    </header>

    <form class="publish-actions panel" aria-label="关键词创作" @submit.prevent="generateKeywords">
      <label class="publish-field">创作主题<input v-model.trim="topic" maxlength="255" placeholder="例如新春庭院"></label>
      <label class="publish-field">关键词<input v-model.trim="keywords" placeholder="以逗号或空格分隔"></label>
      <div class="ai-settings">
        <label>音韵<select v-model="rhymeStandard" :disabled="keywordLoading"><option value="PINGSHUI">平水韵</option><option value="ZHONGHUA_NEW">中华新韵</option></select></label>
        <label>对联类型<select v-model="coupletType" :disabled="keywordLoading"><option value="NORMAL">普通对</option><option value="WUQING">无情对</option></select></label>
        <button class="primary-button" type="submit" :disabled="!keywords || keywordLoading">{{ keywordLoading ? '正在创作' : '生成对联' }}</button>
      </div>
      <p v-if="keywordError" role="alert">{{ keywordError }}</p>
      <article v-for="(couplet, index) in generated" :key="index" class="ai-result">
        <p>{{ couplet.upperLine }}</p><p>{{ couplet.lowerLine }}</p>
        <button type="button" class="secondary-button" @click="draft.upper = couplet.upperLine; draft.lower = couplet.lowerLine">采用此联</button>
      </article>
    </form>

    <section class="publish-stage panel" aria-labelledby="preview-title">
      <div class="publish-stage-heading">
        <h2 id="preview-title">作品预览</h2>
        <button type="button" class="secondary-button" :aria-expanded="themePickerOpen" aria-controls="theme-picker"
          @click="themePickerOpen = !themePickerOpen">{{ themePickerOpen ? '收起主题' : '切换主题' }} · {{ themeName }}</button>
      </div>
      <div class="publish-stage-layout" :class="{ 'publish-stage-layout--picking': themePickerOpen }">
        <div class="publish-art">
          <CoupletArtwork :title="draft.title || '点此编辑标题'" :upper="draft.upper || '点此编辑上联'"
            :lower="draft.lower || '点此编辑下联'" :theme="draft.theme">
            <template #title="{ text }"><button class="art-edit" type="button" aria-label="编辑作品标题" @click="edit('title')">{{ text }}</button></template>
            <template #upper="{ text }"><button class="art-edit" type="button" aria-label="编辑上联" @click="edit('upper')">{{ text }}</button></template>
            <template #lower="{ text }"><button class="art-edit" type="button" aria-label="编辑下联" @click="edit('lower')">{{ text }}</button></template>
          </CoupletArtwork>
        </div>
        <section v-show="themePickerOpen" id="theme-picker" class="theme-picker" aria-labelledby="theme-title">
          <h3 id="theme-title">可选主题</h3>
          <div class="theme-options">
            <button v-for="theme in themes" :key="theme.id" type="button" class="theme-option"
              :aria-pressed="draft.theme === theme.id" @click="draft.theme = theme.id; message = ''">
              <span class="theme-swatch artwork" :class="'artwork--' + theme.id" aria-hidden="true"></span>
              <span>{{ theme.name }}</span>
            </button>
          </div>
        </section>
      </div>
    </section>

    <section class="publish-details panel" aria-labelledby="description-title">
      <div class="publish-stage-heading">
        <h2 id="description-title">作品介绍</h2>
        <button type="button" class="secondary-button" @click="edit('description')">编辑介绍</button>
      </div>
      <button type="button" class="description-text" :class="{ 'description-text--empty': !draft.description }"
        aria-label="编辑作品介绍" @click="edit('description')">{{ draft.description || '点击填写作品的创作背景或寓意' }}</button>
    </section>

    <section class="publish-actions panel" aria-label="创作操作">
      <div class="ai-settings">
        <label>AI 方式
          <select v-model="aiMode">
            <option v-for="mode in visibleAiModes" :key="mode.id" :value="mode.id">{{ mode.label }}</option>
          </select>
        </label>
        <button type="button" class="secondary-button" @click="generateSuggestion">{{ selectedMode.label }}</button>
      </div>
      <div class="draft-actions">
        <p role="status">{{ message }}</p>
        <button v-if="legacyDraft && !savedWork && !route.query.workId" type="button" class="secondary-button"
          @click="draft = { ...legacyDraft }; legacyDraft = null">导入旧草稿</button>
        <button type="button" class="primary-button" :disabled="!ready || saving || workLoading || (!!route.query.workId && !savedWork)" @click="saveDraft">{{ saving ? '正在保存' : '保存草稿' }}</button>
      </div>
    </section>

    <dialog ref="editDialog" class="detail-dialog publish-dialog" aria-labelledby="edit-field-title">
      <form class="publish-dialog-form" @submit.prevent="applyEdit">
        <header class="detail-heading">
          <h2 id="edit-field-title">编辑{{ fieldDetails.label }}</h2>
          <button type="button" class="close-button" aria-label="取消编辑" @click="editDialog?.close()">×</button>
        </header>
        <label class="publish-field">
          {{ fieldDetails.label }}
          <input v-if="fieldDetails.rows === 1" ref="editInput" v-model="fieldValue"
            :placeholder="fieldDetails.placeholder" :maxlength="fieldDetails.limit" />
          <textarea v-else ref="editInput" v-model="fieldValue" :rows="fieldDetails.rows"
            :placeholder="fieldDetails.placeholder" :maxlength="fieldDetails.limit"></textarea>
        </label>
        <footer class="publish-dialog-actions">
          <button type="button" class="secondary-button" @click="editDialog?.close()">取消</button>
          <button type="submit" class="primary-button">确认修改</button>
        </footer>
      </form>
    </dialog>

    <dialog ref="aiDialog" class="detail-dialog publish-dialog" aria-labelledby="ai-dialog-title" @close="closeAi">
      <header class="detail-heading">
        <h2 id="ai-dialog-title">AI · {{ selectedMode.label }}</h2>
        <form method="dialog"><button class="close-button" aria-label="关闭 AI 建议">×</button></form>
      </header>
      <p v-if="aiLoading" role="status">{{ selectedMode.hint }} 正在生成建议…</p>
      <p v-else-if="aiError" role="alert">{{ aiError }}</p>
      <dl v-else-if="appreciation" class="ai-results">
        <div><dt>主题</dt><dd>{{ appreciation.theme }}</dd></div>
        <div><dt>意象</dt><dd>{{ appreciation.imagery }}</dd></div>
        <div><dt>表达手法</dt><dd>{{ appreciation.technique }}</dd></div>
      </dl>
      <div v-else class="ai-results">
        <article v-for="(suggestion, index) in suggestions" :key="index" class="ai-result">
          <h3 v-if="suggestion.group">{{ suggestion.group }}</h3>
          <p v-if="suggestion.title">标题　{{ suggestion.title }}</p>
          <p v-if="suggestion.upper">上联　{{ suggestion.upper }}</p>
          <p v-if="suggestion.lower">下联　{{ suggestion.lower }}</p>
          <button type="button" class="primary-button" @click="useSuggestion(suggestion)">采用建议</button>
        </article>
      </div>
    </dialog>
  </section>
</template>
