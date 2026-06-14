import { request } from '../utils/request';

export function getSkills(page = 1, size = 20) {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size)
  });
  return request(`/skills?${params.toString()}`, {
    method: 'GET',
    auth: true
  });
}

export function getSkillDetail(id) {
  return request(`/skills/${id}`, {
    method: 'GET',
    auth: true
  });
}

export function createSkill(data) {
  return request('/skills', {
    method: 'POST',
    auth: true,
    body: data
  });
}

export function updateSkill(id, data) {
  return request(`/skills/${id}`, {
    method: 'PUT',
    auth: true,
    body: data
  });
}

export function deleteSkill(id) {
  return request(`/skills/${id}`, {
    method: 'DELETE',
    auth: true
  });
}

export function getSessionSkills(sessionId) {
  return request(`/skills/session?sessionId=${encodeURIComponent(sessionId)}`, {
    method: 'GET',
    auth: true
  });
}

export function saveSessionSkills(sessionId, skillIds = []) {
  return request(`/skills/session?sessionId=${encodeURIComponent(sessionId)}`, {
    method: 'PUT',
    auth: true,
    body: { skill_ids: skillIds }
  });
}
