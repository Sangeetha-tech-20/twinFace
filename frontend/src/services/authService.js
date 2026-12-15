import api from './api'

export async function registerUser({ email, password, displayName, dateOfBirth }) {
  const { data } = await api.post('/api/auth/register', { email, password, displayName, dateOfBirth })
  return data
}

export async function loginUser({ email, password }) {
  const { data } = await api.post('/api/auth/login', { email, password })
  return data
}
