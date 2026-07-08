import request from '@/utils/request'

export function generatePayroll(data) {
  return request.post('/payroll/generate', data)
}

export function getPayslips(params) {
  return request.get('/payroll', { params })
}

export function getPayslipDetail(id) {
  return request.get(`/payroll/${id}`)
}

export function confirmPayroll(data) {
  return request.put('/payroll/confirm', data)
}

export function markPaid(id) {
  return request.put(`/payroll/${id}/paid`)
}

export function addAdjustment(id, data) {
  return request.post(`/payroll/${id}/adjustments`, data)
}

export function removeAdjustment(id, adjustmentId) {
  return request.delete(`/payroll/${id}/adjustments/${adjustmentId}`)
}
