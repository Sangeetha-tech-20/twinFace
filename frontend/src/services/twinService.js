import api from './api'

export async function getPersonalityQuestions() {
  const { data } = await api.get('/api/personality/questions')
  return data
}

export async function getPersonalityAnswers(userId) {
  const { data } = await api.get(`/api/users/${userId}/personality/answers`)
  return data
}

export async function savePersonalityAnswer(userId, answer) {
  const { data } = await api.put(`/api/users/${userId}/personality/answers`, answer)
  return data
}

export async function getCharacterMatches(userId) {
  const { data } = await api.get(`/api/users/${userId}/character-matches`)
  return data
}

export async function getDoubleMatches(userId) {
  const { data } = await api.get(`/api/users/${userId}/double-matches`)
  return data
}

export async function getSavedMatches(userId) {
  const { data } = await api.get(`/api/users/${userId}/saved-matches`)
  return data
}

export async function saveMatch(userId, matchId) {
  const { data } = await api.post(`/api/users/${userId}/saved-matches?matchId=${matchId}`)
  return data
}

export async function getProfile(userId) {
  const { data } = await api.get(`/api/users/${userId}/profile`)
  return data
}

export async function saveProfile(userId, profile) {
  const { data } = await api.put(`/api/users/${userId}/profile`, profile)
  return data
}

export async function getFaceConsent(userId) {
  const { data } = await api.get(`/api/users/${userId}/face-consent`)
  return data
}

export async function updateFaceConsent(userId, granted, consentVersion) {
  const path = `/api/users/${userId}/face-consent`
  const request = { consentVersion }
  const { data } = granted
    ? await api.put(path, request)
    : await api.delete(path, { data: request })
  return data
}
