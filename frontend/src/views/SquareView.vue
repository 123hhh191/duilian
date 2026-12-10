<script setup lang="ts">
import { computed, ref } from 'vue'
import CoupletArtwork from '../components/CoupletArtwork.vue'
import SquareDetail from '../components/SquareDetail.vue'
import { sampleCouplets, type SquareCouplet } from '../couplets'

const categories = ['全部', '新春', '山水', '节令', '日常'] as const
const category = ref<typeof categories[number]>('全部')
const query = ref('')
const selected = ref<SquareCouplet | null>(null)
const results = computed(() => {
  const term = query.value.trim().toLowerCase()
  return sampleCouplets.filter(couplet =>
    (category.value === '全部' || couplet.category === category.value) &&
    (!term || [couplet.title, couplet.upper, couplet.lower, couplet.category]
      .some(text => text.toLowerCase().includes(term))),
  )
})

</script>

<template>
  <section class="square" aria-labelledby="square-title">
    <header class="square-heading">
      <div>
        <h1 id="square-title">对联广场</h1>
        <p class="section-note">赏读联文，找一点创作灵感。</p>
      </div>
      <label class="search-box">
        <span class="search-icon" aria-hidden="true"></span>
        <input v-model="query" type="search" aria-label="搜索对联" placeholder="搜索标题或联文" />
      </label>
    </header>

    <div class="filter-row">
      <div class="filters" aria-label="作品分类">
        <button v-for="item in categories" :key="item" type="button"
          :aria-pressed="category === item" @click="category = item">{{ item }}</button>
      </div>
      <span class="sample-label">样例作品</span>
    </div>

    <div v-if="results.length" class="art-grid">
      <article v-for="couplet in results" :key="couplet.id" class="work-card">
        <button type="button" class="work-button" :aria-label="'查看《' + couplet.title + '》'" @click="selected = couplet">
          <CoupletArtwork :title="couplet.title" :upper="couplet.upper" :lower="couplet.lower" :theme="couplet.theme" />
          <span class="work-meta">
            <strong>{{ couplet.title }}</strong>
            <span>{{ couplet.category }}</span>
          </span>
        </button>
      </article>
    </div>
    <div v-else class="empty-state">
      <p>没有找到匹配的对联。</p>
      <button type="button" class="secondary-button" @click="query = ''; category = '全部'">重置筛选</button>
    </div>

    <SquareDetail v-if="selected" :couplet="selected" @close="selected = null" />
  </section>
</template>
