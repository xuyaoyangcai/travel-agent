import { request } from '../utils/request';

export function getConversations(page = 1, size = 20, keyword = '') {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  });
  if (keyword) params.set('keyword', keyword);
  return request(`/conversations?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
}

export function getConversationDetail(sessionId) {
  return request(`/conversations/${encodeURIComponent(sessionId)}`, {
    method: 'GET',
    auth: true
  });
}

export function renameConversation(sessionId, name) {
  return request(`/conversations/${encodeURIComponent(sessionId)}/rename?name=${encodeURIComponent(name)}`, {
    method: 'PUT',
    auth: true
  });
}

export function deleteConversation(sessionId) {
  return request(`/conversations/${encodeURIComponent(sessionId)}`, {
    method: 'DELETE',
    auth: true
  });
}
