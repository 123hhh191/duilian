<script setup lang="ts">
import { useRoute, useRouter } from 'vue-router'
import { ref } from 'vue'
import { api } from './api'

const route = useRoute()
const router = useRouter()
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
    <aside class="sidebar">
      <RouterLink class="wordmark" to="/app" aria-label="联集 · 对联广场">
        <span class="wordmark-stamp" aria-hidden="true">聯</span>
        <span>联集</span>
      </RouterLink>
      <nav class="side-nav" aria-label="主导航">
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
      <button class="secondary-button" type="button" @click="logout">退出登录</button>
      <p v-if="logoutError" role="alert">{{ logoutError }}</p>
    </aside>
    <main class="main-content">
      <RouterView />
    </main>
  </div>
</template>
