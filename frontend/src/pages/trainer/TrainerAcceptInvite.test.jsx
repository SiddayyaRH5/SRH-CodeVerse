/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  validateTrainerInvitation: vi.fn(),
  acceptTrainerInvitation: vi.fn(),
}))

vi.mock("../../api/adminApi", () => ({
  validateTrainerInvitation: mocks.validateTrainerInvitation,
  acceptTrainerInvitation: mocks.acceptTrainerInvitation,
}))

import TrainerAcceptInvite from "./TrainerAcceptInvite"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render(entry) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => {
    root.render(
      <MemoryRouter initialEntries={[entry]}>
        <Routes>
          <Route path="/trainer/accept-invite" element={<TrainerAcceptInvite />} />
        </Routes>
      </MemoryRouter>
    )
  })
}

async function settle() {
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

function setInputValue(el, value) {
  const nativeSetter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, "value").set
  act(() => {
    nativeSetter.call(el, value)
    el.dispatchEvent(new Event("input", { bubbles: true }))
    el.dispatchEvent(new Event("change", { bubbles: true }))
  })
}

beforeEach(() => {
  vi.clearAllMocks()
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("TrainerAcceptInvite", () => {
  it("validates token from query string and activates trainer account", async () => {
    mocks.validateTrainerInvitation.mockResolvedValue({
      data: {
        valid: true,
        email: "new.trainer@kodingtree.com",
        fullName: "Alex Rivera",
      },
    })
    mocks.acceptTrainerInvitation.mockResolvedValue({
      data: {
        id: 42,
        username: "trainer_alex",
        email: "new.trainer@kodingtree.com",
        role: "TRAINER",
        status: "ACTIVE",
      },
    })

    render("/trainer/accept-invite?token=valid-token-123")
    await settle()

    expect(container.textContent).toContain("new.trainer@kodingtree.com")

    const usernameInput = container.querySelector('input[placeholder="e.g. trainer_alex"]')
    const passwordInputs = container.querySelectorAll('input[type="password"]')
    const form = container.querySelector("form")

    setInputValue(usernameInput, "trainer_alex")
    setInputValue(passwordInputs[0], "StrongPass123!")
    setInputValue(passwordInputs[1], "DifferentPass123!")
    act(() => {
      form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }))
    })
    await settle()

    expect(container.textContent).toContain("Passwords do not match.")
    expect(mocks.acceptTrainerInvitation).not.toHaveBeenCalled()

    setInputValue(passwordInputs[1], "StrongPass123!")
    act(() => {
      form.dispatchEvent(new Event("submit", { bubbles: true, cancelable: true }))
    })
    await settle()

    expect(container.textContent).toContain("trainer_alex is active")
    expect(mocks.acceptTrainerInvitation).toHaveBeenCalledWith(
      expect.objectContaining({
        token: "valid-token-123",
        username: "trainer_alex",
        fullName: "Alex Rivera",
      })
    )
  })

  it("shows error message and manual token input when invite token is invalid", async () => {
    mocks.validateTrainerInvitation.mockRejectedValue({
      response: { data: { message: "This invitation has expired" } },
    })

    render("/trainer/accept-invite?token=expired-tok")
    await settle()

    expect(container.textContent).toContain("This invitation has expired")
    expect(container.querySelector('input[placeholder="Paste your invitation token"]')).not.toBeNull()
  })
})
