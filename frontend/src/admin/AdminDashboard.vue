<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'

interface Stats { pageViews: number; visibleWorks: number; registeredUsers: number; pendingReports: number }
const metrics = [
  { key: 'pageViews', label: '累计页面浏览量' }, { key: 'visibleWorks', label: '已上架作品' },
  { key: 'registeredUsers', label: '累计注册用户' }, { key: 'pendingReports', label: '待处理举报' },
] as const
const stats = ref<Stats>()
const days = ref<{day: string; visits: number}[]>([])
const peak = computed(() => Math.max(1, ...days.value.map(day => day.visits)))
const error = ref('')
onMounted(async () => {
  try {
    const [totals, daily] = await Promise.all([api<Stats>('/admin/stats'),
      api<{dayKey: string; visits: number}[]>('/admin/stats/daily')])
    stats.value = totals
    const values = new Map(daily.map(row => [row.dayKey, row.visits]))
    days.value = Array.from({length: 7}, (_, i) => {
      const date = new Date()
      date.setUTCDate(date.getUTCDate() - 6 + i)
      const day = date.toISOString().slice(0, 10)
      return {day, visits: values.get(day) ?? 0}
    })
  } catch (cause) { error.value = cause instanceof Error ? cause.message : '无法加载统计数据。' }
})
</script>
<template>
  <section>
    <header class="admin-page-heading"><h1>网站数据</h1></header>
    <p v-if="error" role="alert">{{ error }}</p><p v-else-if="!stats" role="status">正在读取网站数据</p>
    <template v-else>
      <div class="admin-metrics">
        <article v-for="metric in metrics" :key="metric.key" class="admin-metric admin-card">
          <h2>{{ metric.label }}</h2><p class="admin-metric-number">{{ stats[metric.key].toLocaleString() }}</p>
        </article>
      </div>
      <section class="admin-card admin-traffic"><header class="admin-card-heading"><h2>最近七天浏览量（UTC）</h2><RouterLink class="admin-text-button" to="/admin/reports">处理举报（{{ stats.pendingReports }}）</RouterLink></header>
        <ul class="admin-chart-bars"><li v-for="point in days" :key="point.day">
          <span>{{ point.visits }}</span><div class="admin-bar-track"><span class="admin-bar"
            :style="{height: (100 * point.visits / peak) + '%'}"></span></div>
          <time :datetime="point.day">{{ point.day.slice(5) }}</time>
        </li></ul>
      </section>

    </template>
  </section>
</template>
