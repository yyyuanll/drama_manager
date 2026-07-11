import request from '@/utils/request'

export function getMembers(params) {
  return request.get('/members', { params })
}

export function getMemberDetail(id) {
  return request.get(`/members/${id}`)
}

export function createMember(data) {
  return request.post('/members', data)
}

export function updateMember(id, data) {
  return request.put(`/members/${id}`, data)
}

export function rechargeMember(id, data) {
  return request.post(`/members/${id}/recharge`, data)
}

export function deductMember(id, data) {
  return request.post(`/members/${id}/deduct`, data)
}

export function freezeMember(id) {
  return request.post(`/members/${id}/freeze`)
}

export function adjustSeatLock(id, delta) {
  return request.post(`/members/${id}/seat-lock`, null, { params: { delta } })
}

export function getSeatLockHistory(id) {
  return request.get(`/members/${id}/seat-lock/history`)
}

export function unfreezeMember(id) {
  return request.post(`/members/${id}/unfreeze`)
}

export function getMemberTransactions(id, params) {
  return request.get(`/members/${id}/transactions`, { params })
}

export function getMemberBalance(id) {
  return request.get(`/members/${id}/balance`)
}

export function getLevelConfigs() {
  return request.get('/members/level-configs')
}

export function updateLevelConfig(id, data) {
  return request.put(`/members/level-configs/${id}`, data)
}

export function getTransactions(params) {
  return request.get('/members/transactions', { params })
}
