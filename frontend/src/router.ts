import { createRouter, createWebHistory } from 'vue-router'
import { adminSections } from './admin/catalog'
import SquareView from './views/SquareView.vue'
import PublishView from './views/PublishView.vue'
import ProfileView from './views/ProfileView.vue'
import LoginView from './views/LoginView.vue'
import { api, ApiError, type SessionAccount } from './api'

export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/app' },
    { path: '/login', name: 'login', component: LoginView, meta: { publicPage: true } },
    { path: '/admin/login', name: 'admin-login', component: LoginView, meta: { publicPage: true } },
    { path: '/app', name: 'app', component: SquareView },
    { path: '/app/publish', name: 'publish', component: PublishView },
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
          component: section.id === 'models' ? () => import('./admin/ModelConfigView.vue') : () => import('./admin/AdminSectionView.vue'),
          props: { section },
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
    const account = await api<SessionAccount>('/auth/me')
    if (account.role === expectedRole) return true
  } catch (error) {
    if (!(error instanceof ApiError && error.status === 401)) {
      return { name: to.meta.admin ? 'admin-login' : 'login', query: { next: to.fullPath } }
    }
  }
  return { name: to.meta.admin ? 'admin-login' : 'login', query: { next: to.fullPath } }
})
