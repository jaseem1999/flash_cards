const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api';
const TOKEN_STORAGE_KEY = 'flashcards_auth_token';

export class ApiError extends Error {
  constructor(status, message, fieldErrors = {}) {
    super(message);
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function getStoredToken() {
  return localStorage.getItem(TOKEN_STORAGE_KEY);
}

export function setStoredToken(token) {
  if (token) {
    localStorage.setItem(TOKEN_STORAGE_KEY, token);
  } else {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
  }
}

async function request(path, options = {}) {
  const token = getStoredToken();
  const headers = new Headers(options.headers || {});

  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers,
  });

  if (response.status === 204) {
    return null;
  }

  let data = null;
  const contentType = response.headers.get('content-type') || '';
  if (contentType.includes('application/json')) {
    data = await response.json();
  } else {
    const text = await response.text();
    data = text ? { message: text } : null;
  }

  if (!response.ok) {
    const message = data?.message || `Request failed with status ${response.status}`;
    const fieldErrors = data?.fieldErrors || {};
    throw new ApiError(response.status, message, fieldErrors);
  }

  return data;
}

export const api = {
  // Auth
  register: (payload) => request('/auth/register', { method: 'POST', body: JSON.stringify(payload) }),
  login: (payload) => request('/auth/login', { method: 'POST', body: JSON.stringify(payload) }),
  me: () => request('/auth/me'),

  // Decks
  listDecks: (page = 0, size = 20) => request(`/decks?page=${page}&size=${size}`),
  getDeck: (deckId) => request(`/decks/${deckId}`),
  createDeck: (payload) => request('/decks', { method: 'POST', body: JSON.stringify(payload) }),
  updateDeck: (deckId, payload) => request(`/decks/${deckId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteDeck: (deckId) => request(`/decks/${deckId}`, { method: 'DELETE' }),

  // Cards
  listCards: (deckId, { page = 0, size = 20, search = '', boxNumber = '', dueOnly = false } = {}) => {
    const params = new URLSearchParams({ page: String(page), size: String(size), dueOnly: String(dueOnly) });
    if (search.trim()) params.set('search', search.trim());
    if (boxNumber) params.set('boxNumber', String(boxNumber));
    return request(`/decks/${deckId}/cards?${params.toString()}`);
  },
  createCard: (deckId, payload) =>
    request(`/decks/${deckId}/cards`, { method: 'POST', body: JSON.stringify(payload) }),
  updateCard: (deckId, cardId, payload) =>
    request(`/decks/${deckId}/cards/${cardId}`, { method: 'PUT', body: JSON.stringify(payload) }),
  deleteCard: (deckId, cardId) =>
    request(`/decks/${deckId}/cards/${cardId}`, { method: 'DELETE' }),
  importCardsCsv: (deckId, file) => {
    const formData = new FormData();
    formData.append('file', file);
    return request(`/decks/${deckId}/cards/import`, { method: 'POST', body: formData });
  },

  // Study
  getDueCards: (deckId, page = 0, size = 50) =>
    request(`/decks/${deckId}/study/due?page=${page}&size=${size}`),
  submitReview: (cardId, rating) =>
    request(`/cards/${cardId}/review`, { method: 'POST', body: JSON.stringify({ rating }) }),

  // Stats & Admin
  getStats: (deckId = '', days = 14) => {
    const params = new URLSearchParams({ days: String(days) });
    if (deckId) params.set('deckId', String(deckId));
    return request(`/stats?${params.toString()}`);
  },
  getAdminOverview: () => request('/admin/overview'),
};
