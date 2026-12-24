import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({
  baseURL: '/api',
  timeout: 30000,
})

http.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const config = error.config || {}
    const status = error.response?.status
    const message = error.response?.data?.message || (error.code === 'ECONNABORTED' ? '请求超时，请稍后重试' : '网络异常，请检查服务是否正常')
    const url = config.url || ''
    if (status === 401 && !url.includes('/auth/login') && !url.includes('/auth/me')) {
      window.dispatchEvent(new Event('auth-expired'))
    }
    if (!config.silent) {
      ElMessage.error({ message, grouping: true })
    }
    return Promise.reject(error)
  },
)

export default http