<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { computed, ref, watch } from 'vue'
import { api, type SessionAccount } from './api'

const route = useRoute()
const router = useRouter()
const menuOpen = ref(false)
const toggle = ref<HTMLButtonElement>()
const account = computed(() => route.meta.account as SessionAccount | undefined)
watch(() => route.fullPath, () => { menuOpen.value = false })
function closeMenu() {
  if (menuOpen.value) {
    menuOpen.value = false
    toggle.value?.focus()
  }
}
const logoutError = ref('')

async function logout() {
  logoutError.value = ''
  try {
    await api('/auth/logout', 'POST')
    await router.replace('/login')
  } catch {
    logoutError.value = '退出失败，请重试。'
  }
}
</script>

<template>
  <RouterView v-if="route.meta.admin || route.meta.publicPage" />
  <div v-else class="shell">
    <aside class="sidebar" :class="{ expanded: menuOpen }" @keydown.esc="closeMenu">
      <RouterLink class="wordmark" to="/app" aria-label="联集 · 对联广场">
        <span class="wordmark-stamp" aria-hidden="true">聯</span>
        <span>联集</span>
      </RouterLink>
      <button ref="toggle" class="menu-toggle" type="button" :aria-expanded="menuOpen" aria-controls="sidebar-panel" @click="menuOpen = !menuOpen">{{ menuOpen ? '收起菜单' : '菜单' }}</button>
      <div id="sidebar-panel" class="sidebar-panel">
      <nav class="side-nav" @click="menuOpen = false" aria-label="主导航">
        <RouterLink to="/app" exact-active-class="active">
          <span class="nav-icon grid-icon" aria-hidden="true"></span>对联广场
        </RouterLink>
        <RouterLink to="/app/publish" exact-active-class="active">
          <span class="nav-icon plus-icon" aria-hidden="true"></span>发布
        </RouterLink>
        <RouterLink to="/app/me" exact-active-class="active">
          <span class="nav-icon person-icon" aria-hidden="true"></span>我
        </RouterLink>
      </nav>
      <footer class="sidebar-account">
        <span class="account-seal" aria-hidden="true">{{ account?.loginName.slice(-1) }}</span>
        <span class="account-name">{{ account?.loginName }}</span>
        <button class="sign-out" type="button" aria-label="退出登录" @click="logout">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true"><path d="M10 4H5v16h5m4-13 5 5-5 5m-6-5h11"/></svg>
          <span>退出登录</span>
        </button>
      </footer>
      <p v-if="logoutError" role="alert">{{ logoutError }}</p>
      </div>
    </aside>
    <main class="main-content">
      <RouterView :key="route.name === 'author' ? route.path : undefined" />
    </main>
  </div>
</template>
