import http from './http'

export const login = (data) => http.post('/auth/login', data, { silent: true })
export const logout = () => http.post('/auth/logout', null, { silent: true })
export const fetchMe = () => http.get('/auth/me', { silent: true })

export const listSpaces = () => http.get('/spaces')
export const createSpace = (data) => http.post('/spaces', data)
export const getSpace = (id) => http.get(`/spaces/${id}`)
export const updateSpace = (id, data) => http.put(`/spaces/${id}`, data)
export const deleteSpace = (id) => http.delete(`/spaces/${id}`)
export const listMembers = (spaceId) => http.get(`/spaces/${spaceId}/members`)
export const addMember = (spaceId, data) => http.post(`/spaces/${spaceId}/members`, data)
export const updateMemberRole = (spaceId, memberId, data) => http.put(`/spaces/${spaceId}/members/${memberId}`, data)
export const removeMember = (spaceId, memberId) => http.delete(`/spaces/${spaceId}/members/${memberId}`)

export const listDocs = (spaceId) => http.get(`/spaces/${spaceId}/docs`)
export const createDoc = (spaceId, data) => http.post(`/spaces/${spaceId}/docs`, data || {})
export const importDoc = (spaceId, parentId, file) => {
  const form = new FormData()
  form.append('file', file)
  if (parentId != null) form.append('parentId', parentId)
  return http.post(`/spaces/${spaceId}/docs/import`, form, { timeout: 120000 })
}
export const getDoc = (id) => http.get(`/docs/${id}`)
export const updateDoc = (id, data, config = {}) => http.put(`/docs/${id}`, data, config)
export const moveDoc = (id, data) => http.put(`/docs/${id}/move`, data)
export const deleteDoc = (id) => http.delete(`/docs/${id}`)
export const listVersions = (id) => http.get(`/docs/${id}/versions`)
export const getVersion = (id, versionNo) => http.get(`/docs/${id}/versions/${versionNo}`)
export const rollbackDoc = (id, versionNo) => http.post(`/docs/${id}/versions/${versionNo}/rollback`)
export const deleteVersions = (id, versionNos) => http.delete(`/docs/${id}/versions`, { data: { versionNos } })

export const listComments = (docId) => http.get(`/docs/${docId}/comments`)
export const createComment = (docId, data) => http.post(`/docs/${docId}/comments`, data)
export const deleteComment = (id) => http.delete(`/comments/${id}`)

export const listAttachments = (docId) => http.get(`/docs/${docId}/attachments`)
export const uploadAttachment = (docId, file) => {
  const form = new FormData()
  form.append('file', file)
  return http.post(`/docs/${docId}/attachments`, form, { timeout: 120000 })
}
export const deleteAttachment = (id) => http.delete(`/attachments/${id}`)

export const searchDocs = (params) => http.get('/search', { params, silent: true })

export const listUsers = () => http.get('/admin/users')
export const createUser = (data) => http.post('/admin/users', data)
export const updateUserStatus = (id, enabled) => http.put(`/admin/users/${id}/status`, { enabled })
export const resetUserPassword = (id, password) => http.put(`/admin/users/${id}/password`, { password })
export const updateUserPermissions = (id, data) => http.put(`/admin/users/${id}/permissions`, data)