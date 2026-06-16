import request from '../utils/request'

export function getCollectTasks() {
  return request({ url: '/collect/tasks', method: 'get' })
}

export function runCollectTask(id, payload = {}) {
  return request({ url: `/collect/tasks/${id}/run`, method: 'post', data: payload })
}

export function getCollectTaskRuns(id, limit = 50) {
  return request({ url: `/collect/tasks/${id}/runs`, method: 'get', params: { limit } })
}

export function getDataSources() {
  return request({ url: '/collect/sources', method: 'get' })
}

export function deleteCollectTask(id) {
  return request({ url: `/collect/tasks/${id}`, method: 'delete' })
}
