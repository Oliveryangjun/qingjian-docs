import { defineStore } from 'pinia'
import * as api from '../api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    user: null,
    loaded: false,
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.user),
    isAdmin: (state) => state.user?.systemRole === 'ADMIN',
  },
  actions: {
    async fetchMe() {
      try {
        const res = await api.fetchMe()
        this.user = res.data
      } catch {
        this.user = null
      } finally {
        this.loaded = true
      }
      return this.user
    },
    async login(payload) {
      const res = await api.login(payload)
      this.user = res.data
      this.loaded = true
      return this.user
    },
    async logout() {
      try {
        await api.logout()
      } catch {
        // 即使服务端清理失败，本地也退出登录
      }
      this.clear()
    },
    clear() {
      this.user = null
      this.loaded = true
    },
  },
})