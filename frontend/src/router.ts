import { createRouter, createWebHistory } from 'vue-router'
import { adminSections } from './admin/catalog'
import SquareView from './views/SquareView.vue'
import PublishView from './views/PublishView.vue'
import ProfileView from './views/ProfileView.vue'
import LoginView from './views/LoginView.vue'
import { api, auth } from './api'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/app' },
    { path: '/login', name: 'login', component: LoginView, meta: { publicPage: true } },
    { path: '/admin/login', name: 'admin-login', component: LoginView, meta: { publicPage: true } },
    { path: '/app', name: 'app', component: SquareView },
    { path: '/app/publish', name: 'publish', component: PublishView },
    { path: '/app/authors/:id', name: 'author', component: () => import('./views/AuthorView.vue') },
    { path: '/app/me', name: 'profile', component: ProfileView },
    {
      path: '/admin',
      component: () => import('./views/PortalView.vue'),
      meta: { admin: true },
      children: [
        { path: '', name: 'admin', component: () => import('./admin/AdminDashboard.vue'), meta: { title: '网站数据' } },
        ...adminSections.map(section => ({
          path: section.id,
          name: 'admin-' + section.id,
          component: section.id === 'words' ? () => import('./admin/BannedWordsView.vue')
            : section.id === 'models' ? () => import('./admin/ModelConfigView.vue')
            : section.id === 'templates' ? () => import('./admin/TemplateAdminView.vue') : () => import('./admin/AdminSectionView.vue'),
          props: section.id === 'words' || section.id === 'models' || section.id === 'templates' ? false : { section },
          meta: { title: section.label },
        })),
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/app' },
  ],
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async to => {
  if (to.meta.publicPage) return true
  const expectedRole = to.meta.admin ? 'ADMIN' : 'USER'
  try {
    const account = await auth.current()
    if (account.role === expectedRole) {
      if (to.name === 'author' && to.params.id === account.id) return { name: 'profile' }
      to.meta.account = account
      return true
    }
  } catch {
    // 会话无法确认时回到对应角色的登录入口。
  }
  return { name: to.meta.admin ? 'admin-login' : 'login', query: { next: to.fullPath } }
})

// 仅计已完成的用户端导航；重试沿用同一事件 ID，避免重复计数。
const countedPages = new Map([['login', 'LOGIN'], ['app', 'SQUARE'], ['publish', 'PUBLISH'], ['profile', 'PROFILE']])
router.afterEach((to, _from, failure) => {
  const pageKey = countedPages.get(String(to.name))
  if (failure || !pageKey || !globalThis.crypto?.randomUUID) return
  const visit = { eventId: crypto.randomUUID(), pageKey }
  const send = () => api('/analytics/page-views', 'POST', visit, AbortSignal.timeout(5000))
  void send().catch(() => send()).catch(() => undefined)
})
