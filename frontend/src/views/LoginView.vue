<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const router = useRouter()
const admin = computed(() => route.name === 'admin-login')
const registering = ref(false)
const loginName = ref('')
const password = ref('')
const busy = ref(false)
const error = ref('')

async function submit() {
  busy.value = true
  error.value = ''
  const credentials = { loginName: loginName.value, password: password.value }
  try {
    if (!admin.value && registering.value) {
      await api('/auth/register', 'POST', credentials)
      registering.value = false
    }
    await api(admin.value ? '/admin/auth/login' : '/auth/login', 'POST', credentials)
    const home = admin.value ? '/admin' : '/app'
    const next = route.query.next
    await router.replace(typeof next === 'string' && (next === home || next.startsWith(home + '/')) ? next : home)
  } catch (cause) {
    error.value = cause instanceof Error ? cause.message : '登录失败，请重试。'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-panel" aria-labelledby="login-heading">
      <span class="wordmark-stamp" aria-hidden="true">聯</span>
      <h1 id="login-heading">{{ admin ? '管理员登录' : registering ? '注册联集账号' : '登录联集' }}</h1>
      <form class="login-form" @submit.prevent="submit">
        <label>登录名<input v-model.trim="loginName" autocomplete="username" maxlength="100" required></label>
        <label>密码<input v-model="password" type="password" :autocomplete="registering ? 'new-password' : 'current-password'" required></label>
        <p v-if="error" class="login-error" role="alert">{{ error }}</p>
        <button class="primary-button" type="submit" :disabled="busy">{{ busy ? '请稍候' : registering ? '注册并登录' : '登录' }}</button>
      </form>
      <button v-if="!admin" type="button" class="secondary-button" :disabled="busy" @click="registering = !registering; error = ''">
        {{ registering ? '返回登录' : '创建账号' }}
      </button>
      <RouterLink :to="admin ? '/login' : '/admin/login'">{{ admin ? '用户登录' : '管理员登录' }}</RouterLink>
    </section>
  </main>
</template>

<style scoped>
.login-page { min-height: 100vh; display: grid; place-items: center; padding: 24px; }
.login-panel { width: min(100%, 360px); display: grid; gap: 18px; padding: 32px; border: 1px solid #e5d8c7; border-radius: 16px; background: #fffaf3; }
.login-panel h1 { margin: 0; }
.login-form, .login-form label { display: grid; gap: 10px; }
.login-form input { width: 100%; padding: 10px 12px; border: 1px solid #cfc3b5; border-radius: 6px; font: inherit; background: #fff; }
.login-error { margin: 0; color: #9e2221; }
</style>
