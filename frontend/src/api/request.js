import axios from 'axios'
import { toast } from '../utils/toast'
import router from '../router'

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

request.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

request.interceptors.response.use(
  response => {
    const res = response.data
    if (res.code !== 200) {
      toast.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message))
    }
    return res
  },
  error => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('user')
      toast.error('登录已过期，请重新登录')
      router.push('/login')
    } else {
      toast.error(error.response?.data?.message || '网络错误')
    }
    return Promise.reject(error)
  }
)

export default request
