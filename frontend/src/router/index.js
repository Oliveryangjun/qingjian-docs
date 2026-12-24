import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/app',
    component: () => import('../views/WorkspaceLayout.vue'),
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('../views/HomeView.vue'),
      },
      {
        path: 'spaces/:spaceId',
        name: 'space',
        component: () => import('../views/SpaceOverviewView.vue'),
      },
      {
        path: 'spaces/:spaceId/docs/:docId',
        name: 'doc',
        component: () => import('../views/DocView.vue'),
      },
      {
        path: 'admin/users',
        name: 'admin-users',
        component: () => import('../views/AdminUsersView.vue'),
        meta: { admin: true },
      },
    ],
  },
  {
    path: '/',
    redirect: '/app',
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/app',
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (to.meta.public) {
    if (!auth.loaded) {
      await auth.fetchMe()
    }
    if (to.path === '/login' && auth.user) {
      return '/app'
    }
    return true
  }
  if (!auth.loaded) {
    await auth.fetchMe()
  }
  if (!auth.user) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.meta.admin && !auth.isAdmin) {
    return '/app'
  }
  return true
})

export default router