import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { routeForSessionState } from '@/auth/policy'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {path: '/', redirect: '/profile'},
    {path: '/login', component: () => import('@/views/LoginView.vue'), meta: {public: true}},
    {path: '/change-password', component: () => import('@/views/ChangePasswordView.vue')},
    {path: '/mfa/challenge', component: () => import('@/views/MfaChallengeView.vue')},
    {path: '/mfa/enroll', component: () => import('@/views/MfaEnrollmentView.vue')},
    {path: '/profile', component: () => import('@/views/ProfileView.vue')},
    {path: '/admin/users', component: () => import('@/views/UsersView.vue'), meta: {admin: true}},
    {path: '/admin/users/new', component: () => import('@/views/UserFormView.vue'), meta: {admin: true}},
    {path: '/admin/users/:id/edit', component: () => import('@/views/UserFormView.vue'), meta: {admin: true}},
    {path: '/admin/settings', component: () => import('@/views/SettingsView.vue'), meta: {admin: true}},
    {path: '/admin/audit', component: () => import('@/views/AuditView.vue'), meta: {admin: true}},
    {path: '/:pathMatch(.*)*', redirect: '/'}
  ]
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  await auth.bootstrap()
  if (to.meta.public) {
    if (auth.user) {
      return routeForSessionState(auth.sessionState) ?? '/'
    }
    return true
  }
  if (!auth.user) {
    return {path: '/login', query: {redirect: to.fullPath}}
  }
  const required = routeForSessionState(auth.sessionState)
  if (required && to.path !== required) {
    return required
  }
  if (!required && to.path.startsWith('/mfa/')) {
    return '/'
  }
  if (!required && to.path === '/change-password' && auth.sessionState === 'ACTIVE') {
    // Voluntary password changes are permitted from the profile view only.
    return '/profile'
  }
  if (to.meta.admin && !auth.isAdmin) {
    return '/profile'
  }
  return true
})

export default router
