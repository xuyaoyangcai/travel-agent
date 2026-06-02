import { request } from '../utils/request';

export function createPlan(query, sessionId, ragEnabled) {
  return request('/agent/plan', {
    method: 'POST',
    auth: true,
    body: {
      query,
      session_id: sessionId,
      rag_enabled: ragEnabled
    }
  });
}

export function getHistory(page = 1, size = 10) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  });
  return request(`/agent/history?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
}

export function getHistoryDetail(taskId) {
  return request(`/agent/history/${encodeURIComponent(taskId)}`, {
    method: 'GET',
    auth: true
  });
}

export function getSessionTasks(sessionId, userId) {
  const params = new URLSearchParams({ sessionId });
  if (userId != null && userId !== '') {
    params.set('userId', String(userId));
  }
  return request(`/plan/session-tasks?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
}
