import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from '../App'
import * as authService from '../services/authService'
import * as twinService from '../services/twinService'

const storedUser = {
  id: 42,
  displayName: 'Test User',
  email: 'test@example.com',
  role: 'USER',
}

const savedProfile = {
  id: 3,
  userId: storedUser.id,
  dateOfBirth: '2000-01-01',
  bio: 'Current bio',
  hobbies: 'Reading',
  interests: 'Art',
  visibility: 'ELIGIBLE',
}

const quizQuestions = [
  { id: 1, questionText: 'Question one?', category: 'Values', optionsJson: '["Option A","Option B"]', position: 1 },
  { id: 2, questionText: 'Question two?', category: 'Lifestyle', optionsJson: '["Option A","Option B"]', position: 2 },
  { id: 3, questionText: 'Question three?', category: 'Social', optionsJson: '["Option A","Option B"]', position: 3 },
]

function openAuthenticatedRoute(path) {
  localStorage.setItem('twinspace_access_token', 'test-token')
  localStorage.setItem('twinspace_user', JSON.stringify(storedUser))
  window.history.pushState({}, '', path)
  return render(<App />)
}

describe('TwinSpace app', () => {
  afterEach(() => cleanup())

  beforeEach(() => {
    vi.restoreAllMocks()
    localStorage.clear()
    window.history.replaceState({}, '', '/')
  })

  it('renders the landing page heading', () => {
    render(<App />)
    expect(screen.getByRole('heading', { name: /Find Your Digital Twin/i })).toBeInTheDocument()
  })

  it('loads and saves profile fields and visibility', async () => {
    vi.spyOn(twinService, 'getProfile').mockResolvedValue(savedProfile)
    vi.spyOn(twinService, 'saveProfile').mockImplementation(async (userId, profile) => ({
      ...savedProfile,
      ...profile,
      userId,
    }))
    openAuthenticatedRoute('/profile')

    expect(await screen.findByDisplayValue('Current bio')).toBeInTheDocument()
    expect(screen.getByLabelText('Profile visibility')).toHaveValue('ELIGIBLE')

    fireEvent.click(screen.getByRole('button', { name: 'Edit profile' }))
    fireEvent.change(screen.getByLabelText('Short bio'), { target: { value: 'Updated bio' } })
    fireEvent.change(screen.getByLabelText('Profile visibility'), { target: { value: 'FRIENDS' } })
    fireEvent.click(screen.getByRole('button', { name: 'Save changes' }))

    await waitFor(() => expect(twinService.saveProfile).toHaveBeenCalledWith(
      storedUser.id,
      expect.objectContaining({ bio: 'Updated bio', visibility: 'FRIENDS' }),
    ))
    expect(await screen.findByDisplayValue('Updated bio')).toBeInTheDocument()
  })

  it('persists face consent and profile visibility from privacy settings', async () => {
    vi.spyOn(twinService, 'getProfile').mockResolvedValue(savedProfile)
    vi.spyOn(twinService, 'getFaceConsent').mockResolvedValue({ granted: false })
    vi.spyOn(twinService, 'updateFaceConsent').mockResolvedValue({ granted: true })
    vi.spyOn(twinService, 'saveProfile').mockImplementation(async (userId, profile) => ({
      ...savedProfile,
      ...profile,
      userId,
    }))
    openAuthenticatedRoute('/settings')

    const consent = await screen.findByRole('checkbox', { name: 'Face matching consent' })
    await waitFor(() => expect(consent).not.toBeDisabled())
    fireEvent.click(consent)
    await waitFor(() => expect(twinService.updateFaceConsent).toHaveBeenCalledWith(
      storedUser.id,
      true,
      'v1',
    ))
    expect(consent).toBeChecked()

    const visibility = screen.getAllByRole('combobox', { name: 'Profile visibility' })
      .find(element => !element.disabled)
    fireEvent.change(visibility, {
      target: { value: 'PRIVATE' },
    })
    fireEvent.click(screen.getByRole('button', { name: 'Save visibility' }))
    await waitFor(() => expect(twinService.saveProfile).toHaveBeenCalledWith(
      storedUser.id,
      expect.objectContaining({ dateOfBirth: savedProfile.dateOfBirth, visibility: 'PRIVATE' }),
    ))
  })

  it('sends date of birth during account registration', async () => {
    vi.spyOn(authService, 'registerUser').mockResolvedValue({
      accessToken: 'registered-token',
      user: storedUser,
    })
    vi.spyOn(twinService, 'getCharacterMatches').mockResolvedValue([])
    vi.spyOn(twinService, 'getDoubleMatches').mockResolvedValue([])
    vi.spyOn(twinService, 'getSavedMatches').mockResolvedValue([])
    window.history.pushState({}, '', '/register')
    render(<App />)

    fireEvent.change(screen.getByLabelText('Full name'), { target: { value: 'Test User' } })
    fireEvent.change(screen.getByLabelText('Email address'), { target: { value: storedUser.email } })
    fireEvent.change(screen.getByPlaceholderText('Minimum 8 characters'), { target: { value: 'password123' } })
    fireEvent.change(screen.getByPlaceholderText('Repeat password'), { target: { value: 'password123' } })
    fireEvent.change(screen.getByLabelText('Date of birth'), { target: { value: savedProfile.dateOfBirth } })
    fireEvent.click(screen.getByRole('checkbox', { name: /I confirm that I am 18 or older/ }))
    fireEvent.click(screen.getByRole('checkbox', { name: /I accept the privacy policy and consent terms/ }))
    fireEvent.click(screen.getByRole('button', { name: /Create account/ }))

    await waitFor(() => expect(authService.registerUser).toHaveBeenCalledWith({
      email: storedUser.email,
      password: 'password123',
      displayName: 'Test User',
      dateOfBirth: savedProfile.dateOfBirth,
    }))
  })

  it('resumes saved quiz answers and lets the user edit them', async () => {
    vi.spyOn(twinService, 'getPersonalityQuestions').mockResolvedValue(quizQuestions)
    vi.spyOn(twinService, 'getPersonalityAnswers').mockResolvedValue([
      { questionId: 1, selectedOption: 'Option A', score: 50 },
    ])
    vi.spyOn(twinService, 'savePersonalityAnswer').mockResolvedValue({})
    openAuthenticatedRoute('/personality-quiz')

    expect(await screen.findByText('Question 2 of 3')).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Previous' }))
    expect(screen.getByRole('button', { name: 'Option A' })).toHaveClass('btn-selected')

    fireEvent.click(screen.getByRole('button', { name: 'Option B' }))
    fireEvent.click(screen.getByRole('button', { name: 'Next' }))

    await waitFor(() => expect(twinService.savePersonalityAnswer).toHaveBeenCalledWith(
      storedUser.id,
      { questionId: 1, selectedOption: 'Option B', score: 100 },
    ))
    expect(await screen.findByText('Question 2 of 3')).toBeInTheDocument()
  })

  it('lets a completed quiz be reviewed', async () => {
    vi.spyOn(twinService, 'getPersonalityQuestions').mockResolvedValue(quizQuestions)
    vi.spyOn(twinService, 'getPersonalityAnswers').mockResolvedValue(
      quizQuestions.map(question => ({
        questionId: question.id,
        selectedOption: 'Option A',
        score: 50,
      })),
    )
    openAuthenticatedRoute('/personality-quiz')

    expect(await screen.findByRole('heading', { name: 'Questionnaire complete' })).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Review answers' }))
    expect(await screen.findByText('Question 1 of 3')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Option A' })).toHaveClass('btn-selected')
  })

  it('explains shared and different categories on character matches', async () => {
    vi.spyOn(twinService, 'getCharacterMatches').mockResolvedValue([{
      matchedUserId: 8,
      displayName: 'Character Match',
      characterScore: 75,
      sharedInterests: ['Art'],
      sharedTraits: ['Values'],
      differentTraits: ['Lifestyle'],
    }])
    openAuthenticatedRoute('/character-matches')

    expect(await screen.findByText(/Shared preference categories: Values/)).toBeInTheDocument()
    expect(screen.getByText(/Different preferences: Lifestyle/)).toBeInTheDocument()
  })
})
