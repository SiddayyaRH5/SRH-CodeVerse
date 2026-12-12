/**
 * @vitest-environment jsdom
 */
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { act } from 'react'
import { createRoot } from 'react-dom/client'
import { MemoryRouter } from 'react-router-dom'
import { AuthProvider } from '../../context/AuthContext'
import { ThemeProvider } from '../../context/ThemeContext'
import { ToastProvider } from '../../context/ToastContext'
import Register from './Register'

let container
let root

beforeEach(() => {
  container = document.createElement('div')
  document.body.appendChild(container)
  root = createRoot(container)
})

afterEach(() => {
  if (root) root.unmount()
  if (container) container.remove()
  container = null
  root = null
})

function renderRegister() {
  act(() => {
    root.render(
      <MemoryRouter>
        <ThemeProvider>
          <AuthProvider>
            <ToastProvider>
              <Register />
            </ToastProvider>
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>,
    )
  })
  return container.textContent.replace(/\s+/g, ' ')
}

describe('Register choice screen', () => {
  it('offers Student and Trainer registration only', () => {
    const text = renderRegister()
    expect(text).toContain('Create Student Account')
    expect(text).toContain('Trainer')
    expect(text).not.toContain('Professional')
    expect(text).not.toContain('Organization')
    expect(text).not.toContain('Prototype')
  })

  it('switches to the trainer application form', () => {
    renderRegister()
    act(() => container.querySelector('#register-account-type-trainer')
      .dispatchEvent(new MouseEvent('click', { bubbles: true })))
    const text = container.textContent.replace(/\s+/g, ' ')
    expect(text).toContain('Submit Trainer Application')
    expect(text).toContain('Professional headline')
    expect(container.querySelector('#trainer-email')).not.toBeNull()
    expect(container.querySelector('#trainer-confirmPassword')).not.toBeNull()
  })
})
