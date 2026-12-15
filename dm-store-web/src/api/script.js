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

export function getNightShiftOverrides(scriptId, params) {
  return request.get(`/scripts/${scriptId}/night-shift-overrides`, { params })
}

export function createNightShiftOverride(scriptId, data) {
  return request.post(`/scripts/${scriptId}/night-shift-overrides`, data)
}

export function updateNightShiftOverride(scriptId, id, data) {
  return request.put(`/scripts/${scriptId}/night-shift-overrides/${id}`, data)
}

export function deleteNightShiftOverride(scriptId, id, rowVersion) {
  return request.delete(`/scripts/${scriptId}/night-shift-overrides/${id}`, {
    params: { rowVersion },
  })
}
