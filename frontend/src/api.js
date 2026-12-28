import axios from 'axios'

const defaultHost = typeof window !== 'undefined' && window.location.hostname
  ? window.location.hostname
  : '127.0.0.1'

export const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL || `http://${defaultHost}:8080`

axios.defaults.baseURL = API_BASE_URL

axios.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

axios.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error?.response?.status
    const url = error?.config?.url || ''
    if (status === 401 && !url.includes('/api/auth/login') && !url.includes('/api/auth/register')) {
      clearAuthSession()
      if (typeof window !== 'undefined' && window.location.pathname !== '/login' && window.location.pathname !== '/admin/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  }
)

export function extractApiError(error, fallback = 'Something went wrong. Please try again.') {
  const data = error?.response?.data
  if (data) {
    if (typeof data.message === 'string' && data.message.trim()) return data.message
    if (typeof data.detail === 'string' && data.detail.trim()) return data.detail
    if (typeof data.error === 'string' && data.error.trim()) return data.error
  }
  if (error?.message && error.message !== 'Network Error') {
    return error.message
  }
  if (error?.message === 'Network Error') {
    return 'Cannot reach the backend server. Please verify the API service is running.'
  }
  return fallback
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem('user')
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export function normalizeRoleValue(raw) {
  if (!raw) return ''
  let normalized = String(raw).trim().toUpperCase()
  if (normalized.startsWith('ROLE_')) {
    normalized = normalized.slice(5)
  }
  if (normalized === 'ADMIN' || normalized === 'STUDENT') {
    return normalized
  }
  return ''
}

function decodeJwtRole(token) {
  try {
    if (!token || typeof token !== 'string') return ''
    const parts = token.split('.')
    if (parts.length < 2) return ''
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4)
    const payload = JSON.parse(atob(padded))
    return normalizeRoleValue(payload?.role || payload?.roles?.[0] || payload?.authorities?.[0])
  } catch {
    return ''
  }
}

export function resolveSessionRole(data) {
  if (!data) return ''
  return (
    normalizeRoleValue(data.role) ||
    normalizeRoleValue(data.user?.role) ||
    normalizeRoleValue(data.authorities?.[0]?.authority || data.authorities?.[0]) ||
    decodeJwtRole(data.token)
  )
}

export function getNormalizedRole() {
  const token = localStorage.getItem('token')
  if (!token) return ''
  const normalized =
    decodeJwtRole(token) ||
    normalizeRoleValue(localStorage.getItem('role')) ||
    normalizeRoleValue(getStoredUser()?.role)
  if (normalized) {
    if (localStorage.getItem('role') !== normalized) {
      localStorage.setItem('role', normalized)
    }
    return normalized
  }
  return ''
}

export function setAuthSession(data) {
  clearAuthSession()
  const normalizedRole = resolveSessionRole(data)
  const safeUser = { ...(data?.user || {}), role: normalizedRole }
  localStorage.setItem('token', data.token)
  localStorage.setItem('role', normalizedRole)
  localStorage.setItem('user', JSON.stringify(safeUser))
  return normalizedRole
}

export function clearAuthSession() {
  localStorage.removeItem('token')
  localStorage.removeItem('role')
  localStorage.removeItem('user')
}

export function userStorageKey(prefix) {
  const user = getStoredUser()
  const id = user?.id || user?.email || 'anon'
  return `acm_${prefix}_${id}`
}

export default axios
