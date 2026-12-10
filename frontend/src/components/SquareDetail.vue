<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { api, apiPng, ApiError } from '../api'
import { downloadPng } from '../artwork'
import CoupletArtwork from './CoupletArtwork.vue'
import PngPreview from './PngPreview.vue'
import type { PublicComment, SquarePage, SquareWork } from '../works'

const props = defineProps<{ workId: string; actor: string }>()
const emit = defineEmits<{ close: []; updated: [work: SquareWork] }>()
const dialog = ref<HTMLDialogElement>()
const preview = ref<InstanceType<typeof PngPreview>>()
const work = ref<SquareWork>()
const comments = ref<PublicComment[]>([])
const next = ref<string | null>(null)
const comment = ref('')
const reporting = ref<{targetType: 'WORK' | 'COMMENT'; workId?: string; publicSubmissionId?: string; commentId?: string}>()
const reportReason = ref('OTHER')
const reportMessage = ref('')
const reasons = {ABUSE:'辱骂', SEXUAL:'色情', VIOLENCE:'暴力', ILLEGAL:'违法', FRAUD:'诈骗', SPAM:'垃圾信息', OTHER:'其他'}
function startReport(commentId?: string) {
  if (!work.value) return
  reportMessage.value = ''
  reportReason.value = 'OTHER'
  reporting.value = commentId ? {targetType: 'COMMENT', commentId} :
    {targetType: 'WORK', workId: work.value.id, publicSubmissionId: work.value.publicSubmissionId}
}
function sendReport() {
  if (!reporting.value) return
  const body = {...reporting.value, reason: reportReason.value}
  return run(async () => {
    const result = await api<{reportId:string}>('/reports', 'POST', body, controller.signal)
    reporting.value = undefined
    reportMessage.value = '举报已受理，编号 ' + result.reportId
  })
}
const loading = ref(true)
const busy = ref(false)
const error = ref('')
const controller = new AbortController()
const path = computed(() => '/square/works/' + props.workId)

async function loadComments(cursor?: string) {
  const tail = cursor ? '?cursor=' + encodeURIComponent(cursor) : ''
  const page = await api<SquarePage<PublicComment>>(path.value + '/comments' + tail, 'GET', undefined, controller.signal)
  const shown = cursor ? new Set(comments.value.map(item => item.id)) : new Set()
  comments.value = [...(cursor ? comments.value : []), ...page.items.filter(item => !shown.has(item.id))]
  next.value = page.nextCursor
}

function update(updated: SquareWork) {
  work.value = updated
  emit('updated', updated)
}

async function refresh() {
  update(await api<SquareWork>(path.value, 'GET', undefined, controller.signal))
  await loadComments()
}

async function run(action: () => Promise<void>) {
  if (busy.value) return
  busy.value = true
  error.value = ''
  try {
    await action()
  } catch (cause) {
    if (controller.signal.aborted) return
    error.value = cause instanceof Error ? cause.message : '操作失败，请稍后重试。'
    if (cause instanceof ApiError && cause.status === 404) work.value = undefined
  } finally {
    busy.value = false
    loading.value = false
  }
}

onMounted(() => { dialog.value?.showModal(); run(refresh) })
onUnmounted(() => controller.abort())

function toggleLike() {
  const current = work.value
  if (!current) return
  return run(async () => {
    const like = await api<Pick<SquareWork, 'likedByMe' | 'likeCount'>>(path.value + '/like', current.likedByMe ? 'DELETE' : 'PUT', undefined, controller.signal)
    update({ ...current, ...like })
  })
}

function addComment() {
  const body = comment.value.trim()
  if (!body) return
  return run(async () => {
    await api(path.value + '/comments', 'POST', { body }, controller.signal)
    comment.value = ''
    await refresh()
  })
}

function removeComment(id: string) {
  return run(async () => {
    await api('/comments/' + id, 'DELETE', undefined, controller.signal)
    await refresh()
  })
}

function image(format: 'preview' | 'png', submission: string, signal: AbortSignal) {
  return apiPng(path.value + '/' + format + '?publicSubmissionId=' + encodeURIComponent(submission), 'GET', undefined, signal)
}

function previewArtwork() {
  const submission = work.value?.publicSubmissionId
  if (submission) preview.value?.open(signal => image('preview', submission, signal))
}

function downloadArtwork() {
  const submission = work.value?.publicSubmissionId
  if (submission) return run(async () => {
    downloadPng(await image('png', submission, controller.signal), 'couplet-' + props.workId + '.png')
  })
}
</script>

<template>
  <dialog ref="dialog" class="detail-dialog square-detail" aria-labelledby="detail-title" @close="emit('close')">
    <div v-if="work" class="square-detail-layout">
      <section class="square-detail-media" aria-label="联文">
        <CoupletArtwork :title="work.title || '未命名对联'" :upper="work.upperLine" :lower="work.lowerLine" theme="vermilion" />
        <div class="media-views"><button type="button" @click="previewArtwork">查看作品图片</button></div>
      </section>
      <section class="square-detail-info">
        <div class="square-detail-scroll">
          <header class="square-detail-header">
            <span class="detail-avatar" aria-hidden="true">{{ work.author.loginName.slice(0, 1) }}</span>
            <strong class="detail-author">{{ work.author.loginName }}</strong>
            <button type="button" class="detail-close" aria-label="关闭详情" @click="dialog?.close()">×</button>
          </header>
          <h2 id="detail-title">{{ work.title || '未命名对联' }}</h2>
          <p v-if="work.description" class="detail-description">{{ work.description }}</p>
          <p v-if="error" class="detail-status" role="alert">{{ error }}
            <button type="button" class="quiet-button" :disabled="busy" @click="run(refresh)">刷新作品</button>
          </p>
          <button type="button" class="quiet-button" :disabled="busy" @click="startReport()">举报作品</button>
          <form v-if="reporting" @submit.prevent="sendReport">
            <label>{{ reporting.targetType === 'WORK' ? '作品' : '评论' }}举报原因
              <select v-model="reportReason"><option v-for="(name,code) in reasons" :key="code" :value="code">{{ name }}</option></select>
            </label>
            <button type="submit" :disabled="busy">提交举报</button>
            <button type="button" :disabled="busy" @click="reporting = undefined">取消</button>
          </form>
          <p v-if="reportMessage" role="status">{{ reportMessage }}</p>
          <section class="detail-comments" aria-labelledby="detail-comment-title">
            <h3 id="detail-comment-title">评论 <span>{{ work.commentCount }}</span></h3>
            <ul v-if="comments.length" class="detail-comment-list">
              <li v-for="item in comments" :key="item.id">
                <span class="detail-avatar detail-avatar--small" aria-hidden="true">{{ item.author.loginName.slice(0, 1) }}</span>
                <div><strong>{{ item.author.loginName }}</strong><p>{{ item.body }}</p></div>
                <button v-if="item.author.id === actor" type="button" class="quiet-button" :disabled="busy"
                  aria-label="删除这条评论" @click="removeComment(item.id)">删除</button>
                <button type="button" class="quiet-button" :disabled="busy" @click="startReport(item.id)">举报评论</button>
              </li>
            </ul>
            <p v-else class="detail-empty">还没有评论。</p>
            <button v-if="next" type="button" class="quiet-button" :disabled="busy" @click="run(() => loadComments(next ?? undefined))">更多评论</button>
          </section>
        </div>
        <footer class="square-detail-actions">
          <form class="detail-comment-form" @submit.prevent="addComment">
            <input v-model="comment" aria-label="写评论" placeholder="说点什么…" maxlength="500" :disabled="busy">
            <button type="submit" class="comment-send" :disabled="busy || !comment.trim()">发送</button>
          </form>
          <button type="button" class="detail-action" aria-label="点赞" :aria-pressed="work.likedByMe" :disabled="busy" @click="toggleLike">
            <span aria-hidden="true">{{ work.likedByMe ? '♥' : '♡' }}</span> {{ work.likeCount }}
          </button>
          <button type="button" class="detail-action" :disabled="busy" @click="downloadArtwork">下载 PNG</button>
        </footer>
      </section>
    </div>
    <div v-else class="square-detail-scroll">
      <header class="square-detail-header">
        <h2 id="detail-title">作品详情</h2>
        <button type="button" class="detail-close" aria-label="关闭详情" autofocus @click="dialog?.close()">×</button>
      </header>
      <p v-if="loading" role="status">正在读取作品</p>
      <p v-else-if="error" role="alert">{{ error }}</p>
    </div>
    <PngPreview ref="preview" />
  </dialog>
</template>
