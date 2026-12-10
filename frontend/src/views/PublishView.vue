<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PngPreview from '../components/PngPreview.vue'
import { readDraft, type CoupletDraft } from '../couplets'
import { api, apiPng, ApiError } from '../api'
import { downloadPng, zodiacNames, type TemplateOption } from '../artwork'
import { createAndWait, creationMessage, matchLabels, type Appreciation, type CoupletType, type Expansion, type GeneratedCouplet } from '../creation'
import type { RhymeStandard, Work } from '../works'

const route = useRoute()
const router = useRouter()
const blankDraft = (): CoupletDraft => ({ title: '', upper: '', lower: '', description: '', theme: 'vermilion' })
const draft = ref<CoupletDraft>(blankDraft())
const savedWork = ref<Work>()
const workLoading = ref(false)
const saving = ref(false)
const publishing = ref(false)
const topic = ref('')
const keywords = ref('')
const rhymeStandard = ref<RhymeStandard>('PINGSHUI')
const coupletType = ref<CoupletType>('NORMAL')
const legacyDraft = ref(readDraft())
const generated = ref<GeneratedCouplet[]>([])
watch([rhymeStandard, coupletType], () => { generated.value = [] })
const keywordLoading = ref(false)
const keywordError = ref('')
let keywordRequest: AbortController | undefined
const ready = computed(() => !!draft.value.upper.trim() && !!draft.value.lower.trim())
const message = ref('')
const templates = ref<TemplateOption[]>([])
const templateVersionId = ref<string | null>(null)
const templatesLoading = ref(true)
const templateError = ref('')
const preview = ref<InstanceType<typeof PngPreview>>()
const downloading = ref(false)
const historical = computed(() => templateVersionId.value === savedWork.value?.templateVersionId
  && !!templateVersionId.value && !templates.value.some(option => option.templateVersionId === templateVersionId.value))
const savedArtworkMatches = computed(() => draft.value.title.trim() === (savedWork.value?.title ?? "").trim()
  && draft.value.upper === savedWork.value?.upperLine && draft.value.lower === savedWork.value?.lowerLine)
const canRender = computed(() => ready.value && !workLoading.value && (!route.query.workId || !!savedWork.value)
  && (!historical.value || savedArtworkMatches.value))

async function loadTemplates() {
  templatesLoading.value = true
  templateError.value = ''
  try {
    const firstLoad = !templates.value.length
    templates.value = (await api<{ items: TemplateOption[] }>('/templates')).items
    if (firstLoad && !route.query.workId && !savedWork.value && !templateVersionId.value) templateVersionId.value = templates.value[0]?.templateVersionId ?? null
  } catch (cause) {
    templateError.value = cause instanceof Error ? cause.message : '无法读取模板。'
  } finally {
    templatesLoading.value = false
  }
}

async function renderImage(format: 'preview' | 'png', signal?: AbortSignal) {
  try {
    if (historical.value && savedWork.value) return await apiPng('/works/' + savedWork.value.id + '/' + format, 'GET', undefined, signal)
    return await apiPng('/creation/' + format, 'POST', {
      title: draft.value.title,
      upperLine: draft.value.upper, lowerLine: draft.value.lower, templateVersionId: templateVersionId.value,
    }, signal)
  } catch (cause) {
    if (cause instanceof ApiError && cause.code === 'TEMPLATE_VERSION_UNAVAILABLE') await loadTemplates()
    throw cause
  }
}

async function downloadImage() {
  downloading.value = true
  message.value = ''
  try {
    downloadPng(await renderImage('png'), 'couplet.png')
  } catch (cause) {
    message.value = cause instanceof Error ? cause.message : '暂时无法下载图片。'
  } finally {
    downloading.value = false
  }
}

onMounted(loadTemplates)

const liveImage = ref('')
const liveError = ref('')
const liveLoading = ref(false)
const sample = computed(() => !draft.value.upper.trim() || !draft.value.lower.trim())
const templateName = computed(() => {
  const item = templates.value.find(option => option.templateVersionId === templateVersionId.value)
  return item ? zodiacNames[item.zodiacCode] + '年生肖' : historical.value ? '历史模板' : '默认竖排'
})
watch([templateVersionId, () => draft.value.title, () => draft.value.upper, () => draft.value.lower, templatesLoading,
  workLoading, historical, savedArtworkMatches, () => route.query.workId], (_, __, onCleanup) => {
  liveImage.value = ''
  liveError.value = ''
  liveLoading.value = false
  if (templatesLoading.value || workLoading.value || (route.query.workId && !savedWork.value)) return
  if (historical.value && !savedArtworkMatches.value) return
  const controller = new AbortController()
  let url = ''
  liveLoading.value = true
  const timer = window.setTimeout(async () => {
    try {
      const blob = historical.value ? await renderImage('preview', controller.signal) :
        await apiPng('/creation/preview', 'POST', {
          title: draft.value.title,
          upperLine: draft.value.upper.trim() || '春满人间千门喜',
          lowerLine: draft.value.lower.trim() || '福临庭院万象新',
          templateVersionId: templateVersionId.value,
        }, controller.signal)
      if (!controller.signal.aborted) liveImage.value = url = URL.createObjectURL(blob)
    } catch (cause) {
      if (!controller.signal.aborted) liveError.value = cause instanceof Error ? cause.message : '无法渲染模板。'
    } finally { if (!controller.signal.aborted) liveLoading.value = false }
  }, 260)
  onCleanup(() => { window.clearTimeout(timer); controller.abort(); if (url) URL.revokeObjectURL(url) })
}, { immediate: true })

const aiModes = [
  { id: 'complete', label: '补齐下联', hint: '先填写上联，AI 将为原上联生成下联。' },
  { id: 'caption', label: '拟题与题记', hint: '根据上下联拟写标题和作品介绍。' },
  { id: 'expand', label: '扩写对联', hint: '根据现有联文提供「增加字数」和「丰富表达」两类建议。' },
  { id: 'analyze', label: '赏析对联', hint: '解读本联的主题、意象和表达手法。' },
] as const
type AiMode = typeof aiModes[number]['id']
type Suggestion = { matchLevel?: GeneratedCouplet["matchLevel"]; description?: string; title?: string; upper?: string; lower?: string }
const aiMode = ref<AiMode>('caption')
const selectedMode = computed(() => aiModes.find(({ id }) => id === aiMode.value) ?? aiModes[0])
const aiDialog = ref<HTMLDialogElement | null>(null)
const aiLoading = ref(false)
const aiError = ref('')
const suggestions = ref<Suggestion[]>([])
const expansion = ref<Expansion>()
const expansionSections = [{ key: 'longer', title: '增加字数' }, { key: 'richer', title: '丰富表达' }] as const
const appreciation = ref<Appreciation>()
let aiRequest: AbortController | undefined

async function saveDraft() {
  if (!ready.value || saving.value || workLoading.value) return
  saving.value = true
  try {
    const previous = savedWork.value
    const saved = await api<Work>(previous ? '/works/' + previous.id : '/works', previous ? 'PUT' : 'POST', {
      upperLine: draft.value.upper, lowerLine: draft.value.lower, title: draft.value.title || null,
      description: draft.value.description || null, theme: topic.value || null, rhymeStandard: rhymeStandard.value,
      templateVersionId: templateVersionId.value,
      ...(previous ? { draftVersion: previous.draftVersion } : {}),
    })
    savedWork.value = saved
    if (!previous) await router.replace({ query: { workId: saved.id } })
    message.value = saved.publication.visible ? '修改已通过审核并更新到广场。' : '已保存到我的作品。'
    return saved
  } catch (cause) {
    if (cause instanceof ApiError && cause.code === 'TEMPLATE_VERSION_UNAVAILABLE') await loadTemplates()
    message.value = cause instanceof Error ? cause.message : '保存失败，请稍后重试。'
  } finally {
    saving.value = false
  }
}

async function changePublication(withdraw: boolean) {
  const current = savedWork.value
  if (publishing.value || saving.value || workLoading.value || (withdraw && !current)) return
  publishing.value = true
  message.value = ''
  try {
    const same = current && current.upperLine === draft.value.upper && current.lowerLine === draft.value.lower
      && (current.title || '') === draft.value.title && (current.description || '') === draft.value.description
      && (current.theme || '') === topic.value && current.rhymeStandard === rhymeStandard.value
      && current.templateVersionId === templateVersionId.value
    const target = withdraw || same ? current : await saveDraft()
    if (!target) return
    const path = '/works/' + target.id
    if (withdraw) {
      await api(path + '/publication', 'DELETE')
    } else {
      await api(path + '/publish', 'POST', { draftVersion: target.draftVersion })
    }
    savedWork.value = await api<Work>(path)
    message.value = withdraw ? '已从广场撤回，草稿已保留。' : '作品已通过审核并发布到广场。'
  } catch (cause) {
    message.value = cause instanceof Error ? cause.message : '发布操作失败，请稍后重试。'
  } finally {
    publishing.value = false
  }
}

watch(() => route.query.workId, async (id, previous, onCleanup) => {
  if (id === savedWork.value?.id) return
  closeAi()
  aiDialog.value?.close()
  preview.value?.close()
  keywordRequest?.abort()
  keywordRequest = undefined
  keywordLoading.value = false
  generated.value = []
  keywordError.value = ''
  savedWork.value = undefined
  templateVersionId.value = id ? null : templates.value[0]?.templateVersionId ?? null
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
    templateVersionId.value = work.templateVersionId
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
    const result = await createAndWait({
      mode: 'KEYWORDS', keywords: tokens, ...(topic.value ? { theme: topic.value } : {}),
      rhymeStandard: rhymeStandard.value, coupletType: coupletType.value,
    }, request.signal)
    if (!request.signal.aborted) generated.value = result.couplets
  } catch (cause) {
    if (!request.signal.aborted) keywordError.value = creationMessage(cause)
  } finally {
    if (keywordRequest === request) keywordLoading.value = false
  }
}

function canRunAi() {
  return aiMode.value === 'analyze' || aiMode.value === 'caption' ? ready.value : !!draft.value.upper.trim()
}

async function generateSuggestion(refresh = false) {
  if (aiLoading.value) return
  aiError.value = ''
  if (!refresh) suggestions.value = []
  expansion.value = undefined
  appreciation.value = undefined
  if (!aiDialog.value?.open) aiDialog.value?.showModal()
  if (!canRunAi()) {
    aiError.value = aiMode.value === 'caption' || aiMode.value === 'analyze' ? '请先填写完整的上下联。' : '请先填写上联。'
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
      const result = await createAndWait({ mode: 'CONTINUE', upperLine: top, ...rules,
        ...(refresh ? { excludeLowerLines: suggestions.value.flatMap(item => item.lower ? [item.lower] : []) } : {}) }, request.signal)
      if (!request.signal.aborted) suggestions.value = result.couplets.map(couplet => ({ lower: couplet.lowerLine, matchLevel: couplet.matchLevel }))
      return
    }
    if (mode === 'expand') {
      const result = await createAndWait({
        mode: 'EXPAND', upperLine: top, ...(bottom.trim() ? { lowerLine: bottom } : {}), ...rules,
      }, request.signal)
      if (!request.signal.aborted) expansion.value = result
      return
    }
    if (mode === 'analyze') {
      const result = await createAndWait({ mode: 'ANALYZE', upperLine: top, lowerLine: bottom }, request.signal)
      if (!request.signal.aborted) appreciation.value = result
      return
    }
    const result = await api<{title: string; description: string}>('/creation/caption', 'POST',
      {upperLine: top, lowerLine: bottom, theme: topic.value}, request.signal)
    if (!request.signal.aborted) suggestions.value = [result]
  } catch (error) {
    if (!request.signal.aborted) aiError.value = creationMessage(error)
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
  if (typeof suggestion.description === 'string') draft.value.description = suggestion.description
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

    <div class="studio">
      <section class="panel manuscript">
        <h2>联文手稿</h2>
        <label class="publish-field">作品标题<input v-model="draft.title" maxlength="20" placeholder="给这副联取个名字"></label>
        <label class="publish-field">上联<input v-model="draft.upper" maxlength="32" placeholder="写下上联"></label>
        <label class="publish-field">下联<input v-model="draft.lower" maxlength="32" placeholder="写下下联"></label>
        <label class="publish-field">作品介绍<textarea v-model="draft.description" maxlength="300" rows="3" placeholder="写下联中的意象或创作背景"></textarea></label>
        <div class="assistant-tools"><label>DeepSeek 创作助手
          <select v-model="aiMode"><option v-for="mode in aiModes" :key="mode.id" :value="mode.id">{{ mode.label }}</option></select>
        </label><button type="button" class="secondary-button" @click="generateSuggestion()">获取建议</button></div>
      </section>
      <section class="panel proof">
        <div class="proof-heading"><h2>成图预览</h2><span>{{ templateName }}{{ sample ? ' · 示例联文' : '' }}</span></div>
        <div class="proof-image" :aria-busy="liveLoading">
          <img v-if="liveImage" :src="liveImage" :alt="templateName + '对联预览'">
          <span v-else role="status">{{ liveError || (historical && !savedArtworkMatches ? '保存修改后可预览历史模板' : '正在准备预览…') }}</span>
        </div>
        <fieldset class="template-options" :disabled="templatesLoading || workLoading || saving">
          <legend>图片模板</legend>
          <button v-for="option in templates" :key="option.templateVersionId" type="button"
            :aria-pressed="templateVersionId === option.templateVersionId" @click="templateVersionId = option.templateVersionId">{{ zodiacNames[option.zodiacCode] }}年生肖</button>
          <button type="button" :aria-pressed="templateVersionId === null" @click="templateVersionId = null">默认竖排</button>
          <span v-if="historical">已保存的历史模板</span>
        </fieldset>
        <p v-if="templateError" role="alert">{{ templateError }} <button type="button" @click="loadTemplates">重试</button></p>
        <div class="proof-actions">
          <button class="secondary-button" :disabled="!canRender" @click="preview?.open(signal => renderImage('preview', signal))">放大预览</button>
          <button class="secondary-button" :disabled="!canRender || downloading" @click="downloadImage">下载 PNG</button>
        </div>
      </section>
    </div>
    <details class="panel keywords-panel"><summary>按关键词生成对联</summary>
    <form class="keyword-form" aria-label="关键词创作" @submit.prevent="generateKeywords">
      <label class="publish-field">创作主题<input v-model.trim="topic" maxlength="255" placeholder="例如新春庭院"></label>
      <label class="publish-field">关键词<input v-model.trim="keywords" placeholder="以逗号或空格分隔"></label>
      <div class="ai-settings">
        <label>音韵<select v-model="rhymeStandard" :disabled="keywordLoading"><option value="PINGSHUI">平水韵</option><option value="ZHONGHUA_NEW">中华新韵</option></select></label>
        <label>对联类型<select v-model="coupletType" :disabled="keywordLoading"><option value="NORMAL">普通对</option><option value="WUQING">无情对</option></select></label>
        <button class="primary-button" type="submit" :disabled="!keywords || keywordLoading">{{ keywordLoading ? '正在创作' : '生成对联' }}</button>
      </div>
      <p v-if="keywordError" role="alert">{{ keywordError }}</p>
      <article v-for="(couplet, index) in generated" :key="index" class="ai-result">
        <small v-if="couplet.matchLevel">{{ matchLabels[couplet.matchLevel] }}</small><p>{{ couplet.upperLine }}</p><p>{{ couplet.lowerLine }}</p>
        <button type="button" class="secondary-button" @click="draft.upper = couplet.upperLine; draft.lower = couplet.lowerLine">采用此联</button>
      </article>
    </form>
    </details>
    <section class="publish-actions panel" aria-label="发布操作">
      <div class="draft-actions">
        <p role="status">{{ message }}</p>
        <button v-if="legacyDraft && !savedWork && !route.query.workId" type="button" class="secondary-button"
          @click="draft = { ...legacyDraft }; legacyDraft = null">导入旧草稿</button>
        <button type="button" class="secondary-button" :disabled="!ready || saving || publishing || workLoading || (!!route.query.workId && !savedWork)"
          @click="saveDraft">{{ saving ? '正在审核并保存' : savedWork?.publication.visible ? '保存并更新广场' : '保存草稿' }}</button>
        <button v-if="savedWork?.publication.visible" type="button" class="secondary-button" :disabled="saving || publishing" @click="changePublication(true)">撤回发布</button>
        <button v-else type="button" class="primary-button"
          :disabled="!ready || saving || publishing || workLoading || (!!route.query.workId && !savedWork) || savedWork?.publication.publicationRestricted"
          @click="changePublication(false)">{{ publishing ? '正在审核发布' : '发布到广场' }}</button>
      </div>
    </section>

    <PngPreview ref="preview" />
    <dialog ref="aiDialog" class="detail-dialog publish-dialog" aria-labelledby="ai-dialog-title" @close="closeAi">
      <header class="detail-heading">
        <h2 id="ai-dialog-title">AI · {{ selectedMode.label }}</h2>
        <div class="publish-dialog-actions">
          <button v-if="aiMode === 'complete'" type="button" class="secondary-button" :disabled="aiLoading" @click="generateSuggestion(true)">↻ 换一组</button>
          <form method="dialog"><button class="close-button" aria-label="关闭 AI 建议">×</button></form>
        </div>
      </header>
      <p v-if="aiLoading" role="status">{{ selectedMode.hint }} 正在生成建议…</p>
      <p v-else-if="aiError" role="alert">{{ aiError }}</p>
      <dl v-if="appreciation" class="ai-results">
        <div><dt>主题</dt><dd>{{ appreciation.theme }}</dd></div>
        <div><dt>意象</dt><dd>{{ appreciation.imagery }}</dd></div>
        <div><dt>表达手法</dt><dd>{{ appreciation.technique }}</dd></div>
      </dl>
      <div v-else-if="expansion" class="ai-results">
        <section v-for="group in expansionSections" :key="group.key" :aria-label="group.title">
          <h3>{{ group.title }}</h3>
          <article v-for="(couplet, index) in expansion.groups[group.key]" :key="index" class="ai-result">
            <small v-if="couplet.matchLevel">{{ matchLabels[couplet.matchLevel] }}</small><p>上联　{{ couplet.upperLine }}</p>
            <p>下联　{{ couplet.lowerLine }}</p>
            <button type="button" class="primary-button" @click="useSuggestion({ upper: couplet.upperLine, lower: couplet.lowerLine })">采用建议</button>
          </article>
        </section>
      </div>
      <div v-else-if="suggestions.length" class="ai-results suggestion-list">
        <article v-for="(suggestion, index) in suggestions" :key="index" class="ai-result">
          <small v-if="suggestion.matchLevel">{{ index + 1 }} / {{ suggestions.length }} · {{ matchLabels[suggestion.matchLevel] }}</small><p v-if="suggestion.title">标题　{{ suggestion.title }}</p>
          <p v-if="suggestion.description">题记　{{ suggestion.description }}</p>
          <p v-if="suggestion.upper">上联　{{ suggestion.upper }}</p>
          <p v-if="suggestion.lower">下联　{{ suggestion.lower }}</p>
          <button type="button" class="primary-button" @click="useSuggestion(suggestion)">采用建议</button>
        </article>
      </div>
    </dialog>
  </section>
</template>


<style scoped>
.suggestion-list { max-height: 62dvh; overflow-y: auto; overscroll-behavior: contain; }
.publish-page { max-width: 1180px; }
.studio { display: grid; grid-template-columns: minmax(0,1fr) minmax(0,1.06fr); gap: 16px; align-items: stretch; }
.studio .panel { padding: clamp(16px,2vw,28px); }
.studio h2 { font: 600 1.35rem var(--display); }
.manuscript { display: flex; flex-direction: column; gap: 12px; }
.manuscript .publish-field { margin: 0; color: #d4cec3; font-size: .86rem; }
.manuscript input,.manuscript textarea { color: #f7eee2; padding: 10px 12px; }
.proof-heading,.proof-actions,.assistant-tools { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; }
.proof-heading span { color: var(--muted); font-size: .8rem; }
.proof-image { margin: 16px 0; background: #161716; border-radius: 6px; overflow: hidden; aspect-ratio: 6 / 5; display: grid; place-items: center; }
.proof-image img { width: 100%; height: 100%; object-fit: contain; }
.template-options { border: 0; margin: 0; padding: 0; display: flex; flex-wrap: wrap; gap: 6px; }
.template-options legend { font-size: .86rem; margin-bottom: 8px; }
.template-options button,.assistant-tools select { border: 1px solid var(--edge); border-radius: 5px; background: #191a19; color: inherit; padding: 7px 10px; }
.template-options button[aria-pressed=true] { background: #402e28; border-color: #a46c56; color: #ffd5b7; }
.proof-actions { justify-content: end; margin-top: 14px; }
.assistant-tools { border-top: 1px solid var(--edge); padding-top: 14px; margin-top: auto; }
.assistant-tools label { display: grid; gap: 7px; font-size: .86rem; }
.keywords-panel { margin: 16px 0; }
.keywords-panel summary { cursor: pointer; }
.keyword-form { display: grid; gap: 8px; padding-top: 12px; }
.publish-actions { justify-content: flex-end; }
@media (max-width: 860px) { .studio { grid-template-columns: 1fr; } }
</style>
