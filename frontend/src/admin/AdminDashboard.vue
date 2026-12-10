<script setup lang="ts">
import AdminTable from './AdminTable.vue'
import { adminSections } from './catalog'

const metrics = [
  { label: '页面浏览量', value: '12,846', note: '最近 7 天', tone: 'teal', icon: '↗' },
  { label: '已上架作品', value: '156', note: '当前在广场展示', tone: 'blue', icon: '▤' },
  { label: '累计注册用户', value: '328', note: '累计账号数', tone: 'purple', icon: '◎' },
  { label: '待处理举报', value: '12', note: '等待处理', tone: 'amber', icon: '⚑' },
]
const traffic = [
  { day: '12/04', visits: 1186 }, { day: '12/05', visits: 1560 }, { day: '12/06', visits: 1496 },
  { day: '12/07', visits: 1812 }, { day: '12/08', visits: 2080 }, { day: '12/09', visits: 2018 },
  { day: '12/10', visits: 2694 },
]
const queue = [
  { title: '待处理举报', note: '作品与评论的举报记录', count: '12', to: '/admin/reports', tone: 'amber', icon: '⚑' },
  { title: '待审核内容', note: '待审作品、修改稿及评论', count: '8', to: '/admin/reviews', tone: 'teal', icon: '✓' },
  { title: '未配置服务', note: '创作与审核模型', count: '2', to: '/admin/models', tone: 'blue', icon: '◈' },
]
const review = adminSections.find(({ id }) => id === 'reviews')!
</script>

<template>
  <section aria-labelledby="admin-title">
    <header class="admin-page-heading">
      <div><h1 id="admin-title">网站数据</h1><p>查看站点访问、作品发布和内容审核情况。</p></div>
      <span class="admin-demo-label">样例数据</span>
    </header>

    <div class="admin-metrics">
      <article v-for="metric in metrics" :key="metric.label" class="admin-metric admin-card">
        <div class="admin-metric-top"><h2>{{ metric.label }}</h2><span class="admin-tile-icon" :class="'admin-tile-icon--' + metric.tone" aria-hidden="true">{{ metric.icon }}</span></div>
        <p class="admin-metric-number">{{ metric.value }}</p>
        <p class="admin-metric-note">{{ metric.note }}</p>
      </article>
    </div>

    <div class="admin-overview-grid">
      <section class="admin-card admin-traffic" aria-labelledby="admin-traffic-title">
        <header class="admin-card-heading"><div><h2 id="admin-traffic-title">浏览趋势</h2><p>按日统计页面浏览次数</p></div><span class="admin-period">最近 7 天</span></header>
        <div class="admin-chart">
          <div class="admin-chart-axis" aria-hidden="true"><span>3,000</span><span>2,000</span><span>1,000</span><span>0</span></div>
          <ul class="admin-chart-bars" aria-label="最近七天的每日浏览量">
            <li v-for="point in traffic" :key="point.day" :aria-label="point.day + '，' + point.visits + ' 次浏览'">
              <div class="admin-bar-track"><span class="admin-bar" :style="{ height: (point.visits / 3000 * 100) + '%' }" :title="point.visits + ' 次浏览'"></span></div>
              <span class="admin-bar-label">{{ point.day }}</span>
            </li>
          </ul>
        </div>
      </section>
      <section class="admin-card admin-queue" aria-labelledby="admin-queue-title">
        <header class="admin-card-heading"><div><h2 id="admin-queue-title">待处理事项</h2><p>进入相应列表查看记录</p></div></header>
        <RouterLink v-for="item in queue" :key="item.to" :to="item.to" class="admin-queue-row">
          <span class="admin-tile-icon" :class="'admin-tile-icon--' + item.tone" aria-hidden="true">{{ item.icon }}</span>
          <span class="admin-queue-label"><strong>{{ item.title }}</strong><small>{{ item.note }}</small></span>
          <span class="admin-queue-count">{{ item.count }}</span><span class="admin-chevron" aria-hidden="true">›</span>
        </RouterLink>
      </section>
    </div>

    <section class="admin-card admin-latest" aria-labelledby="admin-latest-title">
      <header class="admin-card-heading"><h2 id="admin-latest-title">最近审核记录</h2><RouterLink class="admin-text-button" to="/admin/reviews">查看全部 <span aria-hidden="true">→</span></RouterLink></header>
      <AdminTable :columns="review.columns" :rows="review.rows" />
    </section>
  </section>
</template>
