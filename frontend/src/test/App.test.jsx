import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import App from '../App'

describe('TwinSpace app', () => {
  it('renders the landing page heading', () => {
    render(<App />)
    expect(screen.getByRole('heading', { name: /Find Your Digital Twin/i })).toBeInTheDocument()
  })
})
