import axios from 'axios'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import router from '@/router'

const service = axios.create({
  baseURL: '/api',
  timeout: 20000
})

let sessionExpiredShown = false

const isLoginRequest = (config) => (config?.url || '').includes('/auth/login')

service.interceptors.request.use(
  (config) => {
    const userStore = useUserStore()
    if (userStore.token) {
      config.headers['Authorization'] = `Bearer ${userStore.token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

service.interceptors.response.use(
  (response) => {
    // 文件流直接返回
    if (response.config.responseType === 'blob') {
      return response
    }
    const res = response.data
    if (res.code === undefined) {
      return res
    }
    if (res.code === 200) {
      return res
    }
    if (res.code === 401) {
      handleUnauthorized()
      return Promise.reject(new Error(res.message || '登录已过期'))
    }
    if (!response.config.silent) {
      ElMessage.error(res.message || '请求失败')
    }
    return Promise.reject(new Error(res.message || '请求失败'))
  },
  (error) => {
    const status = error.response?.status
    const data = error.response?.data
    const config = error.config || {}

    // 登录接口本身失败不触发「登录过期」弹窗
    if (status === 401 && isLoginRequest(config)) {
      ElMessage.error(data?.message || '用户名或密码错误')
      return Promise.reject(error)
    }
    if (config.silent) {
      return Promise.reject(error)
    }
    if (status === 401) {
      handleUnauthorized()
      return Promise.reject(error)
    }
    // 403/404 用后端返回的可读原因 reject，调用方 catch 后可直接展示
    if (status === 403) {
      const msg = data?.message || '没有操作权限'
      ElMessage.error(msg)
      return Promise.reject(new Error(msg))
    }
    if (status === 404) {
      const msg = data?.message || '请求的资源不存在'
      ElMessage.error(msg)
      return Promise.reject(new Error(msg))
    }

    let msg = data?.message
    if (!msg) {
      if (error.code === 'ECONNABORTED') {
        msg = '请求超时，请检查网络或服务是否正常'
      } else if (error.message === 'Network Error') {
        msg = '无法连接后端服务，请确认服务已启动 (http://localhost:8080)'
      } else {
        msg = error.message || '系统异常'
      }
    }
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

function handleUnauthorized() {
  if (sessionExpiredShown) return
  sessionExpiredShown = true
  const userStore = useUserStore()
  userStore.clearAuth()
  ElMessageBox.alert('登录状态已失效，请重新登录', '提示', {
    type: 'warning',
    confirmButtonText: '重新登录',
    callback: () => {
      sessionExpiredShown = false
      router.push('/login')
    }
  }).catch(() => {
    sessionExpiredShown = false
  })
}

export default service
