export function formatTime(value, withYear = true) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return String(value).replace('T', ' ').slice(0, 16)
  const pad = (n) => String(n).padStart(2, '0')
  const y = date.getFullYear()
  const m = pad(date.getMonth() + 1)
  const d = pad(date.getDate())
  const h = pad(date.getHours())
  const min = pad(date.getMinutes())
  return withYear ? `${y}-${m}-${d} ${h}:${min}` : `${m}-${d} ${h}:${min}`
}

export function relativeTime(value) {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return formatTime(value)
  const diff = Date.now() - date.getTime()
  const minute = 60 * 1000
  const hour = 60 * minute
  const day = 24 * hour
  if (diff < minute) return '刚刚'
  if (diff < hour) return `${Math.floor(diff / minute)} 分钟前`
  if (diff < day) return `${Math.floor(diff / hour)} 小时前`
  if (diff < day * 7) return `${Math.floor(diff / day)} 天前`
  return formatTime(value)
}

export function formatSize(bytes) {
  const size = Number(bytes) || 0
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  if (size < 1024 * 1024 * 1024) return `${(size / 1024 / 1024).toFixed(1)} MB`
  return `${(size / 1024 / 1024 / 1024).toFixed(1)} GB`
}

export function escapeHtml(text) {
  return String(text ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

export function highlightText(text, keyword) {
  const safe = escapeHtml(text)
  const word = (keyword || '').trim()
  if (!word) return safe
  const escaped = word.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  return safe.replace(new RegExp(escaped, 'gi'), (match) => `<mark>${match}</mark>`)
}

export const ROLE_LABELS = {
  OWNER: '所有者',
  EDITOR: '编辑者',
  VIEWER: '只读成员',
  ADMIN: '系统管理员',
  USER: '普通成员',
}

export const CHANGE_TYPE_LABELS = {
  CREATE: '创建',
  EDIT: '编辑',
  ROLE: '权限',
  ROLLBACK: '回滚',
  IMPORT: '导入',
  RENAME: '重命名',
}

export function roleLabel(role) {
  return ROLE_LABELS[role] || role || '成员'
}

export function extractErrorMessage(error, fallback = '操作失败，请稍后重试') {
  return error?.response?.data?.message || error?.message || fallback
}

export function isCancel(error) {
  return error === 'cancel' || error === 'close' || error === 'canceled'
}