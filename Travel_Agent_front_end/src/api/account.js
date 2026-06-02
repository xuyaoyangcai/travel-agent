import { request } from '../utils/request';

export function registerAccount(data) {
  return request('/accounts', {
    method: 'POST',
    body: data
  });
}

export function loginAccount(data) {
  return request('/accounts/login', {
    method: 'POST',
    body: data
  });
}

export function getAccountDetail(username) {
  return request(`/accounts/${encodeURIComponent(username)}`, {
    method: 'GET',
    auth: true
  });
}

export function updateAccount(data) {
  return request('/accounts', {
    method: 'PUT',
    body: data,
    auth: true
  });
}
