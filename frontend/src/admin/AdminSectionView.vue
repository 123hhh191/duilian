<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import { api } from '../api'
import type { AdminSection } from './catalog'
import type { Publication, PublicAuthor } from '../works'

const props = defineProps<{ section: AdminSection }>()
type Resource = 'works' | 'comments' | 'accounts' | 'reports' | 'reviews'
interface RecordView {
  id: string; author?: PublicAuthor; loginName?: string; role?: string; status?: string; title?: string
  upperLine?: string; lowerLine?: string; body?: string; deletedAt?: string; reviewStatus?: string
  publication?: Publication; targetType?: string; targetId?: string; reason?: string; resolution?: string
  type?: string; verdict?: string; updatedAt?: string; createdAt?: string; workId?: string; reporterId?: string
  reviewSummary?: {status: string; verdict?: string}; targetSnapshot?: Record<string, unknown>
  attempts?: {attemptNo: number; verdict: string; detail?: string}[]
}
const tabs = ref<'works' | 'comments'>('works')
const resource = computed<Resource>(() => props.section.id === 'content' ? tabs.value :
  props.section.id === 'users' ? 'accounts' : props.section.id as Resource)
const items = ref<RecordView[]>([])
const filterValue = ref('')
const search = ref('')
const filter = computed(() => ({
  accounts: {key:'status', options:[['ACTIVE','正常'],['BANNED','已封禁']]},
  works: {key:'visible', options:[['true','已上架'],['false','未公开']]},
  comments: {key:'deleted', options:[['false','保留'],['true','已删除']]},
  reports: {key:'status', options:['PENDING_REVIEW','PENDING_ACTION','PENDING_MANUAL','CLOSED'].map(v => [v,label(v)])},
  reviews: {key:'status', options:['PENDING','RUNNING','SUCCEEDED','FAILED'].map(v => [v,label(v)])},
})[resource.value])
const next = ref<string | null>(null)
const error = ref('')
const loading = ref(false)
const detail = ref<RecordView>()
const reason = ref('')
const resolution = ref('NO_VIOLATION')
const mutating = ref(false)
const dialog = ref<HTMLDialogElement>()
const statusLabels: Record<string,string> = {
  USER:'普通用户', ADMIN:'管理员', ACTIVE:'正常', BANNED:'已封禁', CLOSED:'已结案', PENDING_REVIEW:'待复核',
  PENDING_MANUAL:'待人工审核', PENDING_ACTION:'待处置', APPROVED:'通过', REJECTED:'违规',
  INCONCLUSIVE:'需人工判断', ERROR:'审核异常', PENDING:'等待中', RUNNING:'进行中', SUCCEEDED:'已完成', FAILED:'失败',
  WORK:'作品', COMMENT:'评论', REPORT:'举报', INITIAL:'首次发布', EDIT:'编辑', REPUBLISH:'重新发布',
  PREWRITE_COMMENT:'评论入库前审核', DRAFT:'草稿', PUBLICATION:'发布', NO_VIOLATION:'未发现违规', ACTION_TAKEN:'已处置', TARGET_UNAVAILABLE:'对象已不可见',
  ABUSE:'辱骂', SEXUAL:'色情', VIOLENCE:'暴力', ILLEGAL:'违法', FRAUD:'诈骗', SPAM:'垃圾信息', OTHER:'其他',
}
const label = (value?: string) => value ? statusLabels[value] ?? value : '—'
function title(row: RecordView) {
  return row.loginName || row.title || row.upperLine || row.body || label(row.targetType || row.type)
}
function state(row: RecordView) {
  if (row.publication) return row.publication.publicationRestricted ? '已限制发布' : row.publication.visible ? '已上架' : '未公开'
  if (row.deletedAt) return '已删除'
  return label(row.status || row.reviewStatus)
}
let pending: AbortController | undefined
async function load(cursor?: string) {
  pending?.abort()
  const request = new AbortController()
  pending = request
  error.value = ''
  loading.value = true
  try {
    const query = new URLSearchParams()
    if (cursor) query.set('cursor', cursor)
    if (filterValue.value) query.set(filter.value.key, filterValue.value)
    if (resource.value === 'accounts' && search.value.trim()) query.set('loginName', search.value.trim())
    const page = await api<{items: RecordView[]; nextCursor: string | null}>('/admin/' + resource.value +
      (query.size ? '?' + query.toString() : ''), 'GET', undefined, request.signal)
    items.value = cursor ? items.value.concat(page.items) : page.items
    next.value = page.nextCursor
  } catch (cause) {
    if (!request.signal.aborted) error.value = cause instanceof Error ? cause.message : '读取失败。'
  } finally { if (!request.signal.aborted) loading.value = false }
}
watch(resource, () => {
  filterValue.value = ''
  search.value = ''
  dialog.value?.close()
  detail.value = undefined
  items.value = []
  next.value = null
  void load()
}, {immediate: true})
onUnmounted(() => pending?.abort())
async function inspect(row: RecordView) {
  detail.value = row
  reason.value = ''
  resolution.value = 'NO_VIOLATION'
  error.value = ''
  dialog.value?.showModal()
  if (!['reviews','reports','works'].includes(resource.value)) return
  const openedResource = resource.value
  try {
    const record = await api<RecordView>('/admin/' + resource.value + '/' + row.id)
    if (resource.value === openedResource && detail.value?.id === row.id && dialog.value?.open) detail.value = record
  } catch (cause) { error.value = cause instanceof Error ? cause.message : '读取详情失败。' }
}
const action = computed(() => {
  const row = detail.value
  if (!row) return null
  if (resource.value === 'accounts' && row.role === 'USER') return row.status === 'BANNED' ?
    {path:'unban',text:'解除封禁'} : {path:'ban',text:'封禁账号'}
  if (resource.value === 'works' && row.publication) return row.publication.publicationRestricted ?
    {path:'restore-publication-eligibility',text:'解除发布限制'} : {path:'take-down',text:'下架并限制发布'}
  if (resource.value === 'comments' && !row.deletedAt) return {path:'remove',text:'删除评论'}
  if (resource.value === 'reports' && ['PENDING_MANUAL','PENDING_ACTION'].includes(row.status ?? '')) return {path:'close',text:'结案'}
  return null
})
async function apply() {
  if (!action.value || !detail.value || !reason.value.trim() || mutating.value) return
  const {path} = action.value
  mutating.value = true
  try {
    await api('/admin/' + resource.value + '/' + detail.value.id + '/' + path, path === 'ban' ? 'PUT' : 'POST',
      {reason: reason.value.trim(), ...(path === 'close' ? {resolution: resolution.value} : {})})
    dialog.value?.close()
    await load()
  } catch (cause) { error.value = cause instanceof Error ? cause.message : '处置失败。' }
  finally { mutating.value = false }
}
</script>

<template>
  <section>
    <header class="admin-page-heading"><div><h1>{{ section.label }}</h1><p>{{ section.description }}</p></div></header>
    <div class="admin-card admin-list">
      <div class="admin-list-tools">
        <label v-if="section.id === 'content'">内容类型 <select v-model="tabs"><option value="works">作品</option><option value="comments">评论</option></select></label>
        <label v-if="resource === 'accounts'">登录名 <input v-model="search" type="search" @keyup.enter="load()"></label>
        <label>状态 <select v-model="filterValue" @change="load()"><option value="">全部</option>
          <option v-for="[code,name] in filter.options" :key="code" :value="code">{{ name }}</option></select></label>
        <button type="button" class="secondary-button" :disabled="loading" @click="load()">查询</button>
      </div>
      <p v-if="error" role="alert">{{ error }}</p>
      <div class="admin-table-wrap"><table class="admin-table"><thead><tr><th>编号</th><th>对象</th><th>状态</th><th>时间</th><th>操作</th></tr></thead>
        <tbody><tr v-for="item in items" :key="item.id"><td>{{ item.id }}</td><td>{{ title(item) }}</td><td>{{ state(item) }}</td>
          <td>{{ item.updatedAt || item.createdAt }}</td><td><button class="admin-text-button" @click="inspect(item)">查看详情</button></td></tr></tbody>
      </table></div>
      <p v-if="loading" role="status">正在读取记录</p><p v-else-if="!items.length && !error">暂无记录。</p>
      <button v-if="next" :disabled="loading" @click="load(next)">加载更多</button>
    </div>
    <dialog ref="dialog" class="admin-dialog">
      <article v-if="detail"><header class="admin-card-heading"><h2>记录详情 · {{ detail.id }}</h2><form method="dialog"><button>关闭</button></form></header>
        <p>{{ title(detail) }} · {{ state(detail) }}</p><p v-if="detail.role">{{ label(detail.role) }}</p>
        <p v-if="detail.author">作者 {{ detail.author.loginName }}（{{ detail.author.id }}）</p>
        <p v-if="detail.lowerLine">{{ detail.lowerLine }}</p>
        <p v-if="detail.targetId">对象编号 {{ detail.targetId }}</p><p v-if="detail.workId">作品编号 {{ detail.workId }}</p>
        <p v-if="detail.reporterId">举报人编号 {{ detail.reporterId }}</p><p v-if="detail.reason">举报分类 {{ label(detail.reason) }}</p>
        <p v-if="detail.targetSnapshot?.publicSubmissionId">公开版本 {{ detail.targetSnapshot.publicSubmissionId }}</p>
        <p v-if="detail.resolution">结案结果 {{ label(detail.resolution) }}</p>
        <p v-if="detail.verdict">审核结果 {{ label(detail.verdict) }}</p>
        <p v-if="detail.reviewSummary">复核 {{ label(detail.reviewSummary.status) }} · {{ label(detail.reviewSummary.verdict) }}</p>
        <p v-for="attempt in detail.attempts" :key="attempt.attemptNo">第 {{ attempt.attemptNo }} 次 · {{ label(attempt.verdict) }} {{ attempt.detail }}</p>
        <form v-if="action" @submit.prevent="apply">
          <label v-if="action.path === 'close'">结案结果 <select v-model="resolution">
            <option value="NO_VIOLATION">未发现违规</option><option value="ACTION_TAKEN">已处置</option><option value="TARGET_UNAVAILABLE">对象已不可见</option>
          </select></label>
          <label>处置原因 <input v-model="reason" required maxlength="200"></label>
          <button type="submit" class="secondary-button" :disabled="mutating || !reason.trim()">{{ action.text }}</button>
        </form>
        <p v-if="error" role="alert">{{ error }}</p>
      </article>
    </dialog>
  </section>
</template>
