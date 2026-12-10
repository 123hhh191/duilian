<script setup lang="ts">
import { computed, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ApiError, auth } from '../api'

const route = useRoute()
const router = useRouter()
const admin = computed(() => route.name === 'admin-login')
const registering = ref(false)
const loginName = ref('')
const password = ref('')
const busy = ref(false)
const error = ref('')
const registered = ref(false)
let pending: AbortController | undefined

function reset() {
  pending?.abort()
  pending = undefined
  busy.value = false
  registering.value = false
  registered.value = false
  loginName.value = ''
  password.value = ''
  error.value = ''
}

watch(admin, reset)
onUnmounted(() => pending?.abort())

function switchMode() {
  registering.value = !registering.value
  registered.value = false
  password.value = ''
  error.value = ''
}

async function submit() {
  if (busy.value) return
  const request = new AbortController()
  pending = request
  busy.value = true
  error.value = ''
  const credentials = { loginName: loginName.value, password: password.value }
  const role = admin.value ? 'ADMIN' : 'USER'
  const next = route.query.next
  const home = role === 'ADMIN' ? '/admin' : '/app'
  const signal = AbortSignal.any([request.signal, AbortSignal.timeout(12000)])
  try {
    if (role === 'USER' && registering.value) {
      await auth.register(credentials, signal)
      if (request.signal.aborted) return
      registering.value = false
      registered.value = true
    }
    await auth.login(credentials, role, signal)
    if (request.signal.aborted) return
    const returnPath = typeof next === 'string' ? router.resolve(next).path : ''
    await router.replace(typeof next === 'string' && returnPath !== '/admin/login'
      && (returnPath === home || returnPath.startsWith(home + '/')) ? next : home)
  } catch (cause) {
    if (request.signal.aborted) return
    if (signal.aborted) error.value = '请求超时，请稍后重试。'
    else if (cause instanceof ApiError && cause.status < 500) error.value = cause.message
    else error.value = '暂时无法连接账号服务，请稍后重试。'
  } finally {
    if (pending === request) {
      pending = undefined
      busy.value = false
    }
  }
}
</script>

<template>
  <main class="login-page">
    <section class="login-panel" aria-labelledby="login-heading">
      <span class="wordmark-stamp" aria-hidden="true">聯</span>
      <h1 id="login-heading">{{ admin ? '管理员登录' : registering ? '注册联集账号' : '登录联集' }}</h1>
      <form class="login-form" @submit.prevent="submit">
        <label>登录名<input v-model.trim="loginName" autocomplete="username" maxlength="100" :minlength="registering ? 3 : undefined" :disabled="busy" required></label>
        <label>密码<input v-model="password" type="password" :autocomplete="registering ? 'new-password' : 'current-password'"
          maxlength="72" :minlength="registering ? 8 : undefined" :disabled="busy" required></label>
        <p v-if="registered && error" role="status">账号已创建，可以重新登录。</p>
        <p v-if="error" class="login-error" role="alert">{{ error }}</p>
        <button class="primary-button" type="submit" :disabled="busy">{{ busy ? '请稍候' : registering ? '注册并登录' : '登录' }}</button>
      </form>
      <button v-if="!admin" type="button" class="secondary-button" :disabled="busy" @click="switchMode">
        {{ registering ? '返回登录' : '创建账号' }}
      </button>
      <RouterLink :to="admin ? '/login' : '/admin/login'">{{ admin ? '用户登录' : '管理员登录' }}</RouterLink>
    </section>
  </main>
</template>

<style scoped>
.login-page { min-height: 100vh; display: grid; place-items: center; padding: 24px; }
.login-panel {
  color-scheme: light;
  color: #000;
  width: min(100%, 360px);
  display: grid;
  gap: 18px;
  padding: 32px;
  border: 1px solid #e5d8c7;
  border-radius: 16px;
  background: #fffaf3;
}
.login-panel h1 { margin: 0; }
.login-form, .login-form label { display: grid; gap: 10px; }
.login-form input { width: 100%; padding: 10px 12px; border: 1px solid #cfc3b5; border-radius: 6px; font: inherit; color: inherit; background: #fff; }
.login-error { margin: 0; color: #9e2221; }
</style>
