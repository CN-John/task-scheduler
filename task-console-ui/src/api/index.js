import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '/api', timeout: 10000, withCredentials: true })

http.interceptors.response.use(
  response => {
    const data = response.data
    if (data && data.success === false) {
      ElMessage.error(data.message || '请求失败')
      return Promise.reject(new Error(data.message))
    }
    return data?.data
  },
  error => {
    const status = error.response?.status
    if (status === 401) {
      if (!location.pathname.startsWith('/login')) {
        ElMessage.warning('登录已过期，请重新登录')
        sessionStorage.removeItem('taskflow_logged_in')
        location.href = '/login'
      }
    } else {
      ElMessage.error(error.response?.data?.message || error.message)
    }
    return Promise.reject(error)
  }
)

export const api = {
  login: data => http.post('/auth/login', data),
  logout: () => http.post('/auth/logout'),
  me: () => http.get('/auth/me'),
  changePassword: data => http.post('/auth/password', data),
  overview: () => http.get('/dashboard/overview'),
  executors: () => http.get('/executors'),
  jobs: () => http.get('/jobs'),
  saveJob: job => http.post('/jobs', job),
  deleteJob: code => http.delete(`/jobs/${code}`),
  enableJob: (code, enabled) => http.put(`/jobs/${code}/status`, null, { params: { enabled } }),
  triggerJob: code => http.post(`/jobs/${code}/trigger`),
  instances: params => http.get('/instances', { params }),
  logs: instanceId => http.get(`/instances/${instanceId}/logs`),
  retryInstance: instanceId => http.post(`/instances/${instanceId}/retry`),
  dags: () => http.get('/dags'),
  dag: code => http.get(`/dags/${code}`),
  saveDag: payload => http.post('/dags', payload),
  startDag: code => http.post(`/dags/${code}/start`),
  dagInstances: code => http.get(`/dags/${code}/instances`),
  nodeInstances: id => http.get(`/dags/instances/${id}/nodes`)
}
