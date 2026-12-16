import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { StrictMode } from 'react'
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
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
  })

  beforeEach(() => {
    vi.restoreAllMocks()
    localStorage.clear()
    window.history.replaceState({}, '', '/')
    vi.spyOn(twinService, 'getMatches').mockResolvedValue([])
    vi.spyOn(twinService, 'getSavedMatches').mockResolvedValue([])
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
    vi.spyOn(twinService, 'getFacePhoto').mockRejectedValue({ response: { status: 404 } })
    vi.spyOn(twinService, 'saveFacePhoto').mockResolvedValue({ id: 33 })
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
      'v2',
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

  it('uses persisted face consent and the face matching API instead of demo matches', async () => {
    vi.spyOn(twinService, 'getFaceConsent').mockResolvedValue({ granted: false })
    vi.spyOn(twinService, 'updateFaceConsent').mockResolvedValue({ granted: true })
    vi.spyOn(twinService, 'getFacePhoto').mockRejectedValue({ response: { status: 404 } })
    vi.spyOn(twinService, 'saveFacePhoto').mockResolvedValue({ id: 33 })
    vi.spyOn(twinService, 'findFaceMatches').mockResolvedValue([{
      matchedUserId: 7,
      displayName: 'Real Match',
      similarityScore: 93.25,
    }])
    const NativeURL = URL
    class TestURL extends NativeURL {}
    TestURL.createObjectURL = vi.fn().mockReturnValue('blob:face')
    TestURL.revokeObjectURL = vi.fn()
    vi.stubGlobal('URL', TestURL)
    openAuthenticatedRoute('/face-matches')

    const consent = await screen.findByRole('checkbox', {
      name: /I consent to face processing/i,
    })
    fireEvent.click(consent)
    await waitFor(() => expect(twinService.updateFaceConsent).toHaveBeenCalledWith(
      storedUser.id,
      true,
      'v2',
    ))

    const file = new File(['image'], 'face.png', { type: 'image/png' })
    fireEvent.change(screen.getByLabelText('Choose photo'), { target: { files: [file] } })
    const findMatchesButton = await screen.findByRole('button', { name: 'Find My Look-Alike' })
    await waitFor(() => expect(findMatchesButton).not.toBeDisabled())
    fireEvent.click(findMatchesButton)

    expect(await screen.findByRole('heading', { name: 'Real Match' })).toBeInTheDocument()
    expect(twinService.findFaceMatches).toHaveBeenCalledWith(storedUser.id, file)
    expect(twinService.saveFacePhoto).toHaveBeenCalledWith(storedUser.id, file)
    expect(screen.queryByRole('heading', { name: 'Aarav' })).not.toBeInTheDocument()
  })

  it('persists the selected face photo when navigating between match pages', async () => {
    vi.spyOn(twinService, 'getFaceConsent').mockResolvedValue({ granted: true })
    vi.spyOn(twinService, 'getFacePhoto').mockRejectedValue({ response: { status: 404 } })
    vi.spyOn(twinService, 'saveFacePhoto').mockResolvedValue({ id: 33 })
    vi.spyOn(twinService, 'calculateCharacterMatches').mockResolvedValue([])
    const NativeURL = URL
    class TestURL extends NativeURL {}
    TestURL.createObjectURL = vi.fn().mockReturnValue('blob:retained-face')
    TestURL.revokeObjectURL = vi.fn()
    vi.stubGlobal('URL', TestURL)
    openAuthenticatedRoute('/face-matches')

    await screen.findByRole('checkbox', { name: /I consent to face processing/i })
    const file = new File(['image'], 'face.png', { type: 'image/png' })
    fireEvent.change(screen.getByLabelText('Choose photo'), { target: { files: [file] } })
    expect(screen.getByAltText('Selected face preview')).toHaveAttribute('src', 'blob:retained-face')
    await screen.findByRole('button', { name: 'Delete saved photo' })

    fireEvent.click(screen.getByRole('link', { name: 'Character Matches' }))
    await screen.findByRole('heading', { name: 'Discover Your Character Match' })
    fireEvent.click(screen.getByRole('link', { name: 'Face Matches' }))

    expect(await screen.findByAltText('Selected face preview')).toHaveAttribute('src', 'blob:retained-face')
    expect(screen.getByLabelText('Choose photo')).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Delete saved photo' })).toBeInTheDocument()
  })

  it('shows the backend face-processing error message', async () => {
    vi.spyOn(twinService, 'getFaceConsent').mockResolvedValue({ granted: true })
    vi.spyOn(twinService, 'getFacePhoto').mockRejectedValue({ response: { status: 404 } })
    vi.spyOn(twinService, 'saveFacePhoto').mockResolvedValue({ id: 33 })
    vi.spyOn(twinService, 'findFaceMatches').mockRejectedValue({
      response: { data: { message: 'No face was detected in the uploaded image.' } },
    })
    const NativeURL = URL
    class TestURL extends NativeURL {}
    TestURL.createObjectURL = vi.fn().mockReturnValue('blob:invalid-face')
    TestURL.revokeObjectURL = vi.fn()
    vi.stubGlobal('URL', TestURL)
    openAuthenticatedRoute('/face-matches')

    await screen.findByRole('checkbox', { name: /I consent to face processing/i })
    const file = new File(['image'], 'face.png', { type: 'image/png' })
    fireEvent.change(screen.getByLabelText('Choose photo'), { target: { files: [file] } })
    const findMatchesButton = await screen.findByRole('button', { name: 'Find My Look-Alike' })
    await waitFor(() => expect(findMatchesButton).not.toBeDisabled())
    fireEvent.click(findMatchesButton)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'No face was detected in the uploaded image.',
    )
  })

  it('restores a previously saved face photo after entering the face page', async () => {
    const blob = new Blob(['saved image'], { type: 'image/png' })
    vi.spyOn(twinService, 'getFaceConsent').mockResolvedValue({ granted: true })
    vi.spyOn(twinService, 'getFacePhoto').mockResolvedValue({ photoId: 55, blob })
    const NativeURL = URL
    class TestURL extends NativeURL {}
    TestURL.createObjectURL = vi.fn().mockReturnValue('blob:saved-face')
    TestURL.revokeObjectURL = vi.fn()
    vi.stubGlobal('URL', TestURL)
    openAuthenticatedRoute('/face-matches')

    expect(await screen.findByAltText('Selected face preview')).toHaveAttribute('src', 'blob:saved-face')
    expect(screen.getByRole('button', { name: 'Delete saved photo' })).toBeInTheDocument()
    expect(screen.getByLabelText('Choose photo')).toBeDisabled()
  })

  it('renders dashboard counts, completion and recent matches from the API', async () => {
    vi.spyOn(twinService, 'getDashboard').mockResolvedValue({
      displayName: 'Test User',
      dateLabel: 'Monday, December 15',
      faceMatchCount: 2,
      characterMatchCount: 4,
      doubleMatchCount: 1,
      savedMatchCount: 3,
      profileCompletionPercent: 60,
      bestMatch: {
        matchId: 12,
        matchedUserId: 13,
        displayName: 'Best Twin',
        overallScore: 95,
      },
      recentMatches: [{
        matchedUserId: 9,
        displayName: 'Recent Twin',
        faceScore: 80,
        characterScore: 90,
        overallScore: 86,
        createdAt: '2026-12-15T00:00:00Z',
      }],
    })
    openAuthenticatedRoute('/dashboard')

    expect(await screen.findByRole('heading', { name: 'Welcome back, Test User!' })).toBeInTheDocument()
    expect(screen.getByText('Monday, December 15')).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Best Twin' })).toBeInTheDocument()
    expect(await screen.findByRole('heading', { name: 'Recent Twin' })).toBeInTheDocument()
    expect(screen.getByText('60%')).toBeInTheDocument()
    expect(twinService.getDashboard).toHaveBeenCalledWith(storedUser.id)
  })

  it('filters match results by name and searchable match details', async () => {
    vi.spyOn(twinService, 'calculateCharacterMatches').mockResolvedValue([
      {
        matchedUserId: 8,
        displayName: 'Alice Wonder',
        characterScore: 82,
        sharedInterests: ['Art'],
        sharedTraits: ['Creativity'],
        differentTraits: [],
      },
      {
        matchedUserId: 9,
        displayName: 'Bob Music',
        characterScore: 74,
        sharedInterests: ['Music'],
        sharedTraits: ['Values'],
        differentTraits: [],
      },
    ])
    openAuthenticatedRoute('/character-matches')

    expect(await screen.findByRole('heading', { name: 'Alice Wonder' })).toBeInTheDocument()
    const search = screen.getByRole('textbox', { name: 'Search matches' })
    fireEvent.change(search, { target: { value: 'ART' } })

    expect(screen.getByRole('heading', { name: 'Alice Wonder' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Bob Music' })).not.toBeInTheDocument()

    fireEvent.change(search, { target: { value: 'no such match' } })
    expect(await screen.findByRole('status')).toHaveTextContent(/No matches found/)

    fireEvent.change(search, { target: { value: '' } })
    expect(await screen.findByRole('heading', { name: 'Bob Music' })).toBeInTheDocument()
  })

  it('opens double matches with the search query and filters results', async () => {
    vi.spyOn(twinService, 'calculateDoubleMatches').mockResolvedValue([
      {
        matchedUserId: 8,
        displayName: 'Target Twin',
        faceScore: 80,
        characterScore: 90,
        overallScore: 86,
        sharedInterests: ['Art'],
      },
      {
        matchedUserId: 9,
        displayName: 'Other Twin',
        faceScore: 70,
        characterScore: 75,
        overallScore: 73,
        sharedInterests: ['Music'],
      },
    ])
    openAuthenticatedRoute('/dashboard')

    const search = screen.getByRole('textbox', { name: 'Search matches' })
    fireEvent.change(search, { target: { value: 'Target' } })
    fireEvent.keyDown(search, { key: 'Enter' })

    expect(await screen.findByRole('heading', { name: 'Target Twin' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Other Twin' })).not.toBeInTheDocument()
    expect(window.location.pathname).toBe('/double-matches')

    fireEvent.change(screen.getByRole('textbox', { name: 'Search matches' }), { target: { value: '' } })
    expect(await screen.findByRole('heading', { name: 'Other Twin' })).toBeInTheDocument()
  })

  it('sends date of birth during account registration', async () => {
    vi.spyOn(authService, 'registerUser').mockResolvedValue({
      accessToken: 'registered-token',
      user: storedUser,
    })
    vi.spyOn(twinService, 'getDashboard').mockResolvedValue({
      displayName: storedUser.displayName,
      dateLabel: 'Monday, December 15',
      faceMatchCount: 0,
      characterMatchCount: 0,
      doubleMatchCount: 0,
      savedMatchCount: 0,
      profileCompletionPercent: 20,
      bestMatch: null,
      recentMatches: [],
    })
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
    vi.spyOn(twinService, 'calculateCharacterMatches').mockResolvedValue([{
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

  it('saves and removes matches through the backend and shows the saved profile name', async () => {
    const matchHistory = [{
      id: 55,
      matchedUserId: 8,
      matchType: 'CHARACTER',
      overallScore: 75,
    }]
    const savedEntry = {
      id: 91,
      match: {
        id: 55,
        matchedUserId: 8,
        matchedUserDisplayName: 'Character Match',
        matchType: 'CHARACTER',
        overallScore: 75,
      },
    }
    const savedEntries = []
    vi.spyOn(twinService, 'calculateCharacterMatches').mockResolvedValue([{
      matchedUserId: 8,
      displayName: 'Character Match',
      characterScore: 75,
      sharedInterests: ['Art'],
      sharedTraits: ['Values'],
      differentTraits: ['Lifestyle'],
    }])
    vi.spyOn(twinService, 'getMatches').mockResolvedValue(matchHistory)
    vi.spyOn(twinService, 'getSavedMatches').mockImplementation(async () => savedEntries)
    vi.spyOn(twinService, 'saveMatch').mockImplementation(async () => {
      savedEntries.push(savedEntry)
      return savedEntry
    })
    vi.spyOn(twinService, 'removeSavedMatch').mockImplementation(async () => {
      savedEntries.splice(0, savedEntries.length)
    })
    openAuthenticatedRoute('/character-matches')

    const saveButton = await screen.findByRole('button', { name: 'Save match' })
    await waitFor(() => expect(saveButton).toBeEnabled())
    fireEvent.click(saveButton)
    await waitFor(() => expect(twinService.saveMatch).toHaveBeenCalledWith(storedUser.id, 55))

    fireEvent.click(screen.getByRole('link', { name: 'Saved Matches' }))
    expect(await screen.findByRole('heading', { name: 'Character Match' })).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Remove saved match' }))
    await waitFor(() => expect(twinService.removeSavedMatch).toHaveBeenCalledWith(storedUser.id, 91))
    expect(await screen.findByRole('heading', { name: 'No saved matches yet' })).toBeInTheDocument()
  })

  it('renders saved face, character, and double matches with their persisted types', async () => {
    vi.spyOn(twinService, 'getSavedMatches').mockResolvedValue([
      {
        id: 1,
        match: {
          id: 11,
          matchedUserId: 21,
          matchedUserDisplayName: 'Face Twin',
          matchType: 'FACE',
          faceScore: 88,
          overallScore: 88,
          explanation: 'Visual resemblance',
        },
      },
      {
        id: 2,
        match: {
          id: 12,
          matchedUserId: 22,
          matchedUserDisplayName: 'Character Twin',
          matchType: 'CHARACTER',
          characterScore: 79,
          overallScore: 79,
          explanation: 'Weighted personality answer compatibility',
        },
      },
      {
        id: 3,
        match: {
          id: 13,
          matchedUserId: 23,
          matchedUserDisplayName: 'Double Twin',
          matchType: 'DOUBLE',
          faceScore: 80,
          characterScore: 90,
          overallScore: 86,
          explanation: 'Weighted face and character compatibility',
        },
      },
    ])
    openAuthenticatedRoute('/saved-matches')

    expect(await screen.findByRole('heading', { name: 'Face Twin' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Character Twin' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Double Twin' })).toBeInTheDocument()
    expect(screen.getAllByText('FACE')).toHaveLength(1)
    expect(screen.getAllByText('CHARACTER')).toHaveLength(1)
    expect(screen.getAllByText('DOUBLE')).toHaveLength(1)
    expect(screen.getByText('Estimated visual resemblance')).toBeInTheDocument()
    expect(screen.getByText('Personality answer compatibility')).toBeInTheDocument()
    expect(screen.getByText('Visual and character compatibility')).toBeInTheDocument()
  })

  it('calculates only double matches with consented face data and shows the empty-state rule', async () => {
    vi.spyOn(twinService, 'calculateDoubleMatches').mockResolvedValue([])
    openAuthenticatedRoute('/double-matches')

    expect(await screen.findByText(/Double matches require active face consent and embeddings for both users/))
      .toBeInTheDocument()
    expect(twinService.calculateDoubleMatches).toHaveBeenCalledWith(storedUser.id)
  })

  it.each([
    ['/character-matches', 'calculateCharacterMatches'],
    ['/double-matches', 'calculateDoubleMatches'],
  ])('records %s calculations once under StrictMode', async (path, method) => {
    const calculate = vi.spyOn(twinService, method).mockResolvedValue([])
    localStorage.setItem('twinspace_access_token', 'test-token')
    localStorage.setItem('twinspace_user', JSON.stringify(storedUser))
    window.history.pushState({}, '', path)
    render(
      <StrictMode>
        <App />
      </StrictMode>,
    )

    await waitFor(() => expect(calculate).toHaveBeenCalledTimes(1))
  })
})
