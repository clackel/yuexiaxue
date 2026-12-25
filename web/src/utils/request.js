import axios from 'axios'
import { toast } from '../components/ui/toast'

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:4000'

const request = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15_000,
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) config.headers.Authorization = token
  return config
})

// 请求发出后可能已经退出或换了账号，只有仍在用同一个 token 时才处理续期和失效
const isCurrentSession = (config) => {
  const sent = config?.headers?.Authorization
  return Boolean(sent) && sent === localStorage.getItem('token')
}

request.interceptors.response.use(
  (response) => {
    const renewed = response.headers['x-renewed-token']
    if (renewed && isCurrentSession(response.config)) {
      window.dispatchEvent(new CustomEvent('yukiss:token-renewed', { detail: renewed }))
    }
    return response
  },
  (error) => {
    const { response, config } = error
    if (response?.status === 401) {
      if (isCurrentSession(config)) {
        window.dispatchEvent(new CustomEvent('yukiss:auth-expired'))
        toast.error('登录状态已失效，请重新登录')
      }
    } else if (!config?.silent) {
      // silent：页面自己处理失败，不弹提示
      toast.error(errorText(error))
    }
    return Promise.reject(error)
  }
)

/** 失败原因：优先用后端给的中文提示 */
export function errorText(error) {
  const message = error.response?.data?.message
  if (message) return message
  return error.response ? '操作没有成功，请稍后再试' : '连接不上服务器，请检查网络'
}

export function apiData(response) {
  const body = response.data
  if (body && typeof body === 'object' && 'success' in body) {
    if (!body.success) throw new Error(body.message || '操作失败')
    return body.data
  }
  return body
}

export default request
