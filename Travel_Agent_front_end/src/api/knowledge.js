import { request } from '../utils/request';

export function getKnowledgeList(page = 1, size = 20, keyword = '', sourceType = '') {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  });
  if (keyword) params.set('keyword', keyword);
  if (sourceType) params.set('sourceType', sourceType);
  return request(`/knowledge?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
}

export function getKnowledgeDetail(id) {
  return request(`/knowledge/${id}`, {
    method: 'GET',
    auth: true
  });
}

export function createKnowledge(title, content, category = '综合') {
  const params = new URLSearchParams({ title, content, category });
  return request(`/knowledge?${params.toString()}`, {
    method: 'POST',
    auth: true
  });
}

export function extractKnowledge(sessionId) {
  return request(`/knowledge/extract/${encodeURIComponent(sessionId)}`, {
    method: 'POST',
    auth: true
  });
}

export function shareKnowledge(knowledgeId, sessionId) {
  return request(`/knowledge/share?knowledgeId=${knowledgeId}&sessionId=${encodeURIComponent(sessionId)}`, {
    method: 'POST',
    auth: true
  });
}

export function renameKnowledge(id, title) {
  return request(`/knowledge/${id}/title?title=${encodeURIComponent(title)}`, {
    method: 'PUT',
    auth: true
  });
}

export function deleteKnowledge(id) {
  return request(`/knowledge/${id}`, {
    method: 'DELETE',
    auth: true
  });
}

export function getSessionKnowledge(sessionId) {
  return request(`/knowledge/session?sessionId=${encodeURIComponent(sessionId)}`, {
    method: 'GET',
    auth: true
  });
}

export function saveSessionKnowledge(sessionId, knowledgeIds = []) {
  return request(`/knowledge/session?sessionId=${encodeURIComponent(sessionId)}`, {
    method: 'PUT',
    auth: true,
    body: { knowledge_ids: knowledgeIds }
  });
}
