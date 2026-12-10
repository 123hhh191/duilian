<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import CoupletArtwork from './CoupletArtwork.vue'
import { readSquareActivity, writeSquareActivity } from '../squareActivity'
import type { SquareCouplet } from '../couplets'

const props = defineProps<{ couplet: SquareCouplet }>()
const emit = defineEmits<{ close: [] }>()
const dialog = ref<HTMLDialogElement | null>(null)
const media = ref<HTMLElement | null>(null)
const downloading = ref(false)
const commentInput = ref<HTMLInputElement | null>(null)
const activity = ref(readSquareActivity())
const comment = ref('')
const report = ref('')
const reporting = ref(false)
const moreOpen = ref(false)
const status = ref('')
const view = ref(0)
const views = ['完整版式', '联文特写']
const comments = computed(() => activity.value.comments[props.couplet.id] ?? [])
const liked = computed(() => activity.value.likes.includes(props.couplet.id))
const collected = computed(() => activity.value.collections.includes(props.couplet.id))
const following = computed(() => activity.value.follows.includes(props.couplet.author))

onMounted(() => dialog.value?.showModal())

function toggle(key: 'likes' | 'collections' | 'follows', id: string) {
  const values = activity.value[key]
  activity.value[key] = values.includes(id) ? values.filter(value => value !== id) : [...values, id]
  persist()
}

function persist() {
  status.value = writeSquareActivity(activity.value) ? '' : '浏览器无法保存本次操作。'
}

function addComment() {
  const text = comment.value.trim()
  if (!text) return
  activity.value.comments[props.couplet.id] = [...comments.value, { id: crypto.randomUUID(), text }]
  comment.value = ''
  persist()
}

function removeComment(id: string) {
  activity.value.comments[props.couplet.id] = comments.value.filter(item => item.id !== id)
  persist()
}

function submitReport() {
  const text = report.value.trim()
  if (!text) return
  activity.value.reports[props.couplet.id] = text
  persist()
  if (!status.value) {
    status.value = '举报说明已保存在当前浏览器。'
    reporting.value = false
    report.value = ''
  }
}

async function downloadArtwork() {
  const artwork = media.value?.querySelector<HTMLElement>('.artwork')
  if (!artwork || downloading.value) return

  downloading.value = true
  status.value = ''
  try {
    const { toBlob } = await import('html-to-image')
    const image = await toBlob(artwork, { pixelRatio: 2, skipFonts: true })
    if (!image) throw new Error('PNG is empty')

    const url = URL.createObjectURL(image)
    const file = document.createElement('a')
    file.href = url
    file.download = props.couplet.title.replace(/[<>:"/\\|?*]/g, '＿') + '.png'
    dialog.value?.append(file)
    file.click()
    file.remove()
    window.setTimeout(() => URL.revokeObjectURL(url), 1000)
  } catch {
    status.value = '下载失败，请重试。'
  } finally {
    downloading.value = false
  }
}

function moveView(direction: number) {
  view.value = (view.value + direction + views.length) % views.length
}
</script>

<template>
  <dialog ref="dialog" class="detail-dialog square-detail" aria-labelledby="detail-title"
    @close="emit('close')" @click.self="dialog?.close()">
    <div class="square-detail-layout">
      <section ref="media" class="square-detail-media" :class="{ 'square-detail-media--zoom': view === 1 }" aria-label="作品预览"
        @keydown.left.prevent="moveView(-1)" @keydown.right.prevent="moveView(1)">
        <CoupletArtwork :title="couplet.title" :upper="couplet.upper" :lower="couplet.lower" :theme="couplet.theme" />
        <div class="media-position" aria-live="polite">{{ view + 1 }} / {{ views.length }}</div>
        <button type="button" class="media-arrow media-arrow--previous" aria-label="上一视图" @click="moveView(-1)">‹</button>
        <button type="button" class="media-arrow media-arrow--next" aria-label="下一视图" @click="moveView(1)">›</button>
        <div class="media-views" aria-label="预览视图">
          <button v-for="(label, index) in views" :key="label" type="button" :aria-pressed="view === index"
            @click="view = index">{{ label }}</button>
        </div>
      </section>

      <section class="square-detail-info">
        <div class="square-detail-scroll">
          <header class="square-detail-header">
            <span class="detail-avatar" aria-hidden="true">{{ couplet.author.slice(0, 1) }}</span>
            <strong class="detail-author">{{ couplet.author }}</strong>
            <button type="button" class="follow-button" :aria-pressed="following"
              @click="toggle('follows', couplet.author)">{{ following ? '已关注' : '关注' }}</button>
            <button type="button" class="detail-close" aria-label="关闭详情" autofocus @click="dialog?.close()">×</button>
          </header>

          <h2 id="detail-title">{{ couplet.title }}</h2>
          <p class="detail-description">{{ couplet.description }}</p>
          <div class="detail-meta">
            <span>{{ couplet.category }} · 样例作品</span>
            <div class="detail-more">
              <button type="button" class="detail-more-trigger" aria-label="更多操作"
                :aria-expanded="moreOpen" aria-controls="square-more-actions" @click="moreOpen = !moreOpen">···</button>
              <div v-show="moreOpen" id="square-more-actions" class="detail-more-actions">
                <button type="button" class="secondary-button" @click="reporting = !reporting; moreOpen = false">
                  {{ reporting ? '取消举报' : '举报作品' }}
                </button>
              </div>
            </div>
          </div>
          <form v-if="reporting" class="detail-report" @submit.prevent="submitReport">
            <label>举报说明<input v-model="report" maxlength="200" required placeholder="填写举报原因" /></label>
            <button type="submit" class="secondary-button" :disabled="!report.trim()">保存举报说明</button>
          </form>
          <p v-if="status" class="detail-status" role="status">{{ status }}</p>

          <section class="detail-comments" aria-labelledby="detail-comment-title">
            <h3 id="detail-comment-title">评论 <span>{{ comments.length }}</span></h3>
            <ul v-if="comments.length" class="detail-comment-list">
              <li v-for="item in comments" :key="item.id">
                <span class="detail-avatar detail-avatar--small" aria-hidden="true">我</span>
                <div><strong>我</strong><p>{{ item.text }}</p></div>
                <button type="button" class="quiet-button" aria-label="删除这条评论" @click="removeComment(item.id)">删除</button>
              </li>
            </ul>
            <p v-else class="detail-empty">还没有评论。</p>
          </section>
        </div>

        <footer class="square-detail-actions">
          <form class="detail-comment-form" @submit.prevent="addComment">
            <input ref="commentInput" v-model="comment" aria-label="写评论" placeholder="说点什么…" maxlength="200" />
            <button v-if="comment.trim()" type="submit" class="comment-send">发送</button>
          </form>
          <button type="button" class="detail-action" aria-label="点赞" :aria-pressed="liked" @click="toggle('likes', couplet.id)">
            <span aria-hidden="true">{{ liked ? '♥' : '♡' }}</span>点赞
          </button>
          <button type="button" class="detail-action" aria-label="收藏" :aria-pressed="collected" @click="toggle('collections', couplet.id)">
            <span aria-hidden="true">{{ collected ? '★' : '☆' }}</span>收藏
          </button>
          <button type="button" class="detail-action" aria-label="评论" @click="commentInput?.focus()">
            <span class="bubble-icon" aria-hidden="true"></span>评论<span v-if="comments.length" class="comment-count">{{ comments.length }}</span>
          </button>
          <button type="button" class="detail-action" :disabled="downloading" @click="downloadArtwork">
            <span aria-hidden="true">↓</span>{{ downloading ? '生成中' : '下载' }}
          </button>
        </footer>
      </section>
    </div>
  </dialog>
</template>
