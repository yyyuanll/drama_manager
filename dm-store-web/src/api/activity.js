import request from '@/utils/request'

export function getActivities(params) {
  return request.get('/seat-activities', { params })
}

export function getActivityDetail(id) {
  return request.get(`/seat-activities/${id}`)
}

export function createActivity(data) {
  return request.post('/seat-activities', data)
}

export function updateActivity(id, data) {
  return request.put(`/seat-activities/${id}`, data)
}

export function deleteActivity(id) {
  return request.delete(`/seat-activities/${id}`)
}

export function grantSeats(data) {
  return request.post('/seat-activities/grant', data)
}

export function getGrantRecords(params) {
  return request.get('/seat-activities/grants', { params })
}
