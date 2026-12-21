import request from '@/utils/request'

export function getSchedules(params) {
  return request.get('/schedules', { params })
}

export function getScheduleCalendar(params) {
  return request.get('/schedules/calendar', { params })
}

export function getScheduleCalendarLeaves(params) {
  return request.get('/schedules/calendar/leaves', { params })
}

export function createSchedule(data) {
  return request.post('/schedules', data)
}

export function updateSchedule(id, data) {
  return request.put(`/schedules/${id}`, data)
}

export function deleteSchedule(id) {
  return request.delete(`/schedules/${id}`)
}

export function getScheduleDetail(id) {
  return request.get(`/schedules/${id}`)
}

export function getDmStaffs(params) {
  return request.get('/dm-staff', { params })
}

export function getDmStaffDetail(id) {
  return request.get(`/dm-staff/${id}`)
}

export function createDmStaff(data) {
  return request.post('/dm-staff', data)
}

export function updateDmStaff(id, data) {
  return request.put(`/dm-staff/${id}`, data)
}

export function deleteDmStaff(id) {
  return request.delete(`/dm-staff/${id}`)
}

export function addDmSkill(dmId, data) {
  return request.post(`/dm-staff/${dmId}/skills`, data)
}

export function addDmSkillBatch(dmId, data) {
  return request.post(`/dm-staff/${dmId}/skills/batch`, data)
}

export function removeDmSkill(dmId, skillId) {
  return request.delete(`/dm-staff/${dmId}/skills/${skillId}`)
}

export function getLeaves(params) {
  return request.get('/leaves', { params })
}

export function createLeave(data) {
  return request.post('/leaves', data)
}

export function updateLeave(id, data) {
  return request.put(`/leaves/${id}`, data)
}

export function deleteLeave(id) {
  return request.delete(`/leaves/${id}`)
}

export function getShifts(params) {
  return request.get('/shifts', { params })
}

export function createShift(data) {
  return request.post('/shifts', data)
}

export function checkIn(id) {
  return request.put(`/shifts/${id}/check-in`)
}

export function checkOut(id) {
  return request.put(`/shifts/${id}/check-out`)
}

export function cancelSchedule(id) {
  return request.put(`/schedules/${id}/cancel`)
}

export function previewNight(data) {
  return request.post('/schedules/night-preview', data)
}

export function updateActualEnd(id, data) {
  return request.put(`/schedules/${id}/actual-end`, data)
}

export function getAvailableDms({ scriptId, scheduleDate, startTime, endDate, endTime, excludeScheduleId }) {
  return request.get('/schedules/characters/available-dms', {
    params: { scriptId, scheduleDate, startTime, endDate, endTime, excludeScheduleId },
  })
}
