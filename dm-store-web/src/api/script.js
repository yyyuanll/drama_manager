import request from '@/utils/request'

export function getScripts(params) {
  return request.get('/scripts', { params })
}

export function getScriptDetail(id) {
  return request.get(`/scripts/${id}`)
}

export function createScript(data) {
  return request.post('/scripts', data)
}

export function updateScript(id, data) {
  return request.put(`/scripts/${id}`, data)
}

export function deleteScript(id) {
  return request.delete(`/scripts/${id}`)
}

export function disableScript(id) {
  return request.put(`/scripts/${id}/disable`)
}

export function enableScript(id) {
  return request.put(`/scripts/${id}/enable`)
}

export function getNightShiftConfig() {
  return request.get('/night-shift-configs')
}

export function saveNightShiftConfig(data) {
  return request.put('/night-shift-configs', data)
}

export function getNightShiftOverrides(params) {
  return request.get('/night-shift-overrides', { params })
}

export function createNightShiftOverride(data) {
  return request.post('/night-shift-overrides', data)
}

export function updateNightShiftOverride(id, data) {
  return request.put(`/night-shift-overrides/${id}`, data)
}

export function deleteNightShiftOverride(id) {
  return request.delete(`/night-shift-overrides/${id}`)
}
