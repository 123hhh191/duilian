<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { adminSections } from '../admin/catalog'
import '../admin/admin.css'

const route = useRoute()
const router = useRouter()
const logoutError = ref('')
const title = computed(() => String(route.meta.title || '网站数据'))
const status = ref<'checking' | 'up' | 'down'>('checking')
const request = new AbortController()
const labels = { checking: '正在检查服务', up: '后端已连接', down: '后端暂不可用' }

onMounted(async () => {
  const timeout = window.setTimeout(() => request.abort(), 5000)
  try {
    const response = await fetch('/api/v1/health', { signal: request.signal })
    const health: { status?: string } = await response.json()
    status.value = response.ok && health.status === 'UP' ? 'up' : 'down'
  } catch {
    status.value = 'down'
  } finally {
    window.clearTimeout(timeout)
  }
})

onUnmounted(() => request.abort())

async function logout() {
  logoutError.value = ''
  try {
    await api('/auth/logout', 'POST')
    await router.replace('/admin/login')
  } catch {
    logoutError.value = '退出失败，请重试。'
  }
}
</script>

<template>
  <div class="admin-shell">
    <aside class="admin-sidebar">
      <RouterLink to="/admin" class="admin-brand" aria-label="联集管理端首页">
        <span class="admin-brand-mark" aria-hidden="true">聯</span>
        <span>联集<span class="admin-brand-caption">管理端</span></span>
      </RouterLink>
      <nav class="admin-nav" aria-label="管理端导航">
        <div class="admin-nav-group">
          <p>运营管理</p>
          <RouterLink to="/admin" exact-active-class="active"><span aria-hidden="true">⊞</span>网站数据</RouterLink>
          <RouterLink v-for="item in adminSections.slice(0, 4)" :key="item.id" :to="'/admin/' + item.id" exact-active-class="active">
            <span aria-hidden="true">{{ item.icon }}</span>{{ item.label }}
          </RouterLink>
        </div>
        <div class="admin-nav-group">
          <p>系统配置</p>
          <RouterLink v-for="item in adminSections.slice(4)" :key="item.id" :to="'/admin/' + item.id" exact-active-class="active">
            <span aria-hidden="true">{{ item.icon }}</span>{{ item.label }}
          </RouterLink>
        </div>
      </nav>
    </aside>
    <div class="admin-frame">
      <header class="admin-topbar">
        <div class="admin-breadcrumb"><span>管理端</span><span aria-hidden="true">／</span><strong>{{ title }}</strong></div>
        <div class="admin-topbar-actions">
          <span class="admin-health" :class="'admin-health--' + status" role="status">{{ labels[status] }}</span>
          <button class="admin-user-link" type="button" @click="logout">退出登录</button>
          <span v-if="logoutError" role="alert">{{ logoutError }}</span>
        </div>
      </header>
      <main class="admin-content">
        <RouterView :key="route.path" />
      </main>
    </div>
  </div>
</template>
