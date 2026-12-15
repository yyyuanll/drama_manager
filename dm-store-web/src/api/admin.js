import request from '@/utils/request'

export function getDashboard() {
  return request.get('/admin/dashboard')
}

export function getMonthlySummary(params) {
  return request.get('/admin/monthly-summary', { params })
}

export function getStoreInfo() {
  return request.get('/admin/store')
}

export function updateStoreInfo(data) {
  return request.put('/admin/store', data)
}

export function getExpenses(params) {
  return request.get('/admin/expenses', { params })
}

export function createExpense(data) {
  return request.post('/admin/expenses', data)
}

export function updateExpense(id, data) {
  return request.put(`/admin/expenses/${id}`, data)
}

export function deleteExpense(id) {
  return request.delete(`/admin/expenses/${id}`)
}
