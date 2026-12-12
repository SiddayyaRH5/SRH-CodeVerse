/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  submitTrainerApplication: vi.fn(),
}))

vi.mock("../../api/trainerApplicationApi", () => ({
  submitTrainerApplication: mocks.submitTrainerApplication,
}))

import TrainerApplicationForm from "./TrainerApplicationForm"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter><TrainerApplicationForm /></MemoryRouter>
  ))
}

function setInput(selector, value) {
  const input = container.querySelector(selector)
  const prototype = input.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
  const setter = Object.getOwnPropertyDescriptor(prototype, "value").set
  act(() => {
    setter.call(input, value)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

function submit() {
  act(() => container.querySelector("form").dispatchEvent(
    new Event("submit", { bubbles: true, cancelable: true })))
}

async function settle() {
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

function fillValidForm() {
  setInput("#trainer-fullName", "Alice Trainer")
  setInput("#trainer-username", "alice_trainer")
  setInput("#trainer-email", "alice@example.com")
  setInput("#trainer-password", "StrongPass1")
  setInput("#trainer-confirmPassword", "StrongPass1")
  setInput("#trainer-professionalHeadline", "Java trainer")
  setInput("#trainer-areasOfExpertise", "Java, Spring")
  setInput("#trainer-biography", "Ten years of teaching.")
}

beforeEach(() => {
  vi.clearAllMocks()
  window.localStorage.clear()
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("TrainerApplicationForm", () => {
  it("submits the application and shows the pending-approval state", async () => {
    mocks.submitTrainerApplication.mockResolvedValue({
      data: { id: 7, status: "PENDING_APPROVAL" },
    })
    render()
    fillValidForm()
    submit()
    await settle()

    expect(mocks.submitTrainerApplication).toHaveBeenCalledTimes(1)
    expect(mocks.submitTrainerApplication.mock.calls[0][0]).toMatchObject({
      username: "alice_trainer",
      email: "alice@example.com",
      professionalHeadline: "Java trainer",
    })
    expect(container.textContent).toContain("Application submitted for review")
    expect(container.textContent).toContain("PENDING_APPROVAL")
    expect(container.textContent).not.toContain("Trainer Dashboard")
  })

  it("blocks submission when the passwords do not match", async () => {
    render()
    fillValidForm()
    setInput("#trainer-confirmPassword", "DifferentPass1")
    submit()
    await settle()

    expect(mocks.submitTrainerApplication).not.toHaveBeenCalled()
    expect(container.textContent).toContain("Passwords do not match")
  })

  it("shows the backend error message when the application is rejected", async () => {
    mocks.submitTrainerApplication.mockRejectedValue({
      response: { data: { message: "An account with this username or email already exists" } },
    })
    render()
    fillValidForm()
    submit()
    await settle()

    expect(container.textContent).toContain("An account with this username or email already exists")
  })
})
