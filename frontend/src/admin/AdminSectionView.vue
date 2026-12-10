<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import AdminTable from './AdminTable.vue'
import { statusTone, type AdminRecord, type AdminSection } from './catalog'

const props = defineProps<{ section: AdminSection }>()
const query = ref('')
const status = ref('')
const selected = ref<AdminRecord | null>(null)
const modal = ref<HTMLDialogElement | null>(null)
const statuses = computed(() => Array.from(new Set(props.section.rows.map(row => row.status))))
const results = computed(() => {
  const term = query.value.trim().toLowerCase()
  return props.section.rows.filter(row =>
    (!status.value || row.status === status.value) &&
    (!term || [row.id, ...row.cells].some(cell => cell.toLowerCase().includes(term))),
  )
})

async function inspect(row: AdminRecord) {
  selected.value = row
  await nextTick()
  modal.value?.showModal()
}
</script>

<template>
  <section aria-labelledby="section-title">
    <header class="admin-page-heading">
      <div><h1 id="section-title">{{ section.label }}</h1><p>{{ section.description }}</p></div>
      <span class="admin-demo-label">样例数据</span>
    </header>
    <div class="admin-card admin-list">
      <div class="admin-list-tools">
        <label class="admin-search"><span aria-hidden="true">⌕</span><input v-model="query" type="search" aria-label="搜索记录" placeholder="搜索记录" /></label>
        <label class="admin-select">状态
          <select v-model="status" aria-label="状态"><option value="">全部状态</option><option v-for="item in statuses" :key="item" :value="item">{{ item }}</option></select>
        </label>
        <span class="admin-record-count" role="status">共 {{ results.length }} 条记录</span>
      </div>
      <AdminTable :columns="section.columns" :rows="results" inspectable @inspect="inspect" />
    </div>
    <dialog ref="modal" class="admin-dialog" aria-labelledby="admin-record-title">
      <div v-if="selected">
        <header class="admin-card-heading">
          <div><h2 id="admin-record-title">记录详情</h2><p>{{ selected.id }}</p></div>
          <form method="dialog"><button type="submit" class="admin-dialog-close" aria-label="关闭记录详情">×</button></form>
        </header>
        <dl class="admin-record-details">
          <div v-for="(column, index) in section.columns" :key="column"><dt>{{ column }}</dt><dd>{{ selected.cells[index] }}</dd></div>
          <div><dt>状态</dt><dd><span class="admin-status" :class="'admin-status--' + statusTone(selected.status)">{{ selected.status }}</span></dd></div>
        </dl>
      </div>
    </dialog>
  </section>
</template>
