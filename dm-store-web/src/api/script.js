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

export function getNightShiftConfig(scriptId) {
  return request.get(`/scripts/${scriptId}/night-shift-config`)
}

export function saveNightShiftConfig(scriptId, data) {
  return request.put(`/scripts/${scriptId}/night-shift-config`, data)
}

export function getNightOverrides(scriptId, params) {
  return request.get(`/scripts/${scriptId}/night-overrides`, { params })
}

export function replaceNightOverride(scriptId, openDate, data) {
  return request.put(`/scripts/${scriptId}/night-overrides/${openDate}`, data)
}
