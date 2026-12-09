/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  initiateRecovery: vi.fn(),
  resendRecoveryOtp: vi.fn(),
  completeRecovery: vi.fn(),
  navigate: vi.fn(),
}))

vi.mock("../../api/otpApi", async () => {
  const actual = await vi.importActual("../../api/otpApi")
  return {
    ...actual,
    initiateRecovery: mocks.initiateRecovery,
    resendRecoveryOtp: mocks.resendRecoveryOtp,
    completeRecovery: mocks.completeRecovery,
  }
})

vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom")
  return { ...actual, useNavigate: () => mocks.navigate }
})

import ForgotPassword from "./ForgotPassword"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(<MemoryRouter><ForgotPassword /></MemoryRouter>))
}

function setInput(selector, value) {
  const input = container.querySelector(selector)
  const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set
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

async function reachOtpStep() {
  mocks.initiateRecovery.mockResolvedValue({
    status: 202,
    data: { message: "If an account exists for that email, a recovery code has been sent.", expiresInSeconds: 300 },
  })
  setInput("#forgot-password-email", "user@example.com")
  submit()
  await settle()
}

async function enterOtp(code = "123456") {
  for (let i = 0; i < 6; i++) setInput(`#recovery-otp-${i}`, code[i])
}

beforeEach(() => {
  vi.clearAllMocks()
  vi.spyOn(console, "error").mockImplementation(() => {})
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("ForgotPassword OTP flow", () => {
  it("renders the email step with validation", () => {
    render()
    expect(container.textContent).toContain("Email address")
    expect(container.textContent).toContain("Send verification code")
    submit()
    expect(container.textContent).toContain("Enter a valid email address")
  })

  it("shows the generic backend response and a resend countdown", async () => {
    render()
    await reachOtpStep()
    expect(container.textContent).toContain("If an account exists")
    expect(container.textContent).toContain("Resend in 60s")
    expect(mocks.initiateRecovery).toHaveBeenCalledWith({ email: "user@example.com" })
    expect(container.textContent).toContain("If an account exists")
  })

  it("blocks resend during the cooldown", async () => {
    render()
    await reachOtpStep()
    const button = [...container.querySelectorAll("button")].find((b) => b.textContent.includes("Resend"))
    expect(button.disabled).toBe(true)
    act(() => button.click())
    await settle()
    expect(mocks.resendRecoveryOtp).not.toHaveBeenCalled()
  })

  it("shows invalid and expired OTP feedback", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    submit()
    await settle()
    setInput("#new-password", "NewPass1")
    setInput("#confirm-password", "NewPass1")
    mocks.completeRecovery.mockRejectedValueOnce({
      response: { status: 400, data: { message: "That code is incorrect" } },
    })
    submit()
    await settle()
    expect(container.textContent).toContain("incorrect")
    expect(container.textContent).toContain("Verification code")
  })

  it("requires matching passwords before completion", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    submit()
    await settle()
    setInput("#new-password", "NewPass1")
    setInput("#confirm-password", "Different1")
    submit()
    await settle()
    expect(container.textContent).toContain("Passwords do not match")
    expect(mocks.completeRecovery).not.toHaveBeenCalled()
  })

  it("completes recovery and redirects to login", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    submit()
    await settle()
    setInput("#new-password", "NewPass1")
    setInput("#confirm-password", "NewPass1")
    mocks.completeRecovery.mockResolvedValue({
      status: 200,
      data: { message: "Your password has been updated.", expiresInSeconds: 0 },
    })
    submit()
    await settle()
    expect(mocks.completeRecovery).toHaveBeenCalledWith({
      email: "user@example.com", otp: "123456", newPassword: "NewPass1",
    })
    expect(container.textContent).toContain("updated")
    await act(async () => { await new Promise((resolve) => setTimeout(resolve, 1300)) })
    expect(mocks.navigate).toHaveBeenCalledWith("/login")
  })

  it("returns to the email step from OTP", async () => {
    render()
    await reachOtpStep()
    const back = [...container.querySelectorAll("button")].find((b) => b.textContent.includes("Back to email"))
    expect(back).toBeTruthy()
    act(() => back.click())
    await settle()
    expect(container.querySelector("#forgot-password-email")).toBeTruthy()
    expect(container.textContent).not.toContain("Verification code")
  })

  it("toggles password visibility", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    submit()
    await settle()
    const input = container.querySelector("#new-password")
    expect(input.type).toBe("password")
    const toggle = container.querySelector('[aria-label="Show passwords"]')
    act(() => toggle.click())
    expect(container.querySelector("#new-password").type).toBe("text")
  })

  it("rejects a weak password before calling the backend", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    submit()
    await settle()
    setInput("#new-password", "short")
    setInput("#confirm-password", "short")
    submit()
    await settle()
    expect(container.textContent).toContain("at least 6 characters")
    expect(mocks.completeRecovery).not.toHaveBeenCalled()
  })

  it("shows expired OTP feedback from the backend", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    submit()
    await settle()
    setInput("#new-password", "NewPass1")
    setInput("#confirm-password", "NewPass1")
    mocks.completeRecovery.mockRejectedValueOnce({
      response: { status: 400, data: { message: "This code has expired" } },
    })
    submit()
    await settle()
    expect(container.textContent).toContain("expired")
    expect(container.textContent).toContain("Verification code")
  })

  it("does not authenticate the user after recovery", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    submit()
    await settle()
    setInput("#new-password", "NewPass1")
    setInput("#confirm-password", "NewPass1")
    mocks.completeRecovery.mockResolvedValue({ status: 200, data: { message: "Password updated." } })
    submit()
    await settle()
    expect(localStorage.getItem("srhcodeverse_token")).toBeNull()
  })

  it("maps network failures safely", async () => {
    render()
    mocks.initiateRecovery.mockRejectedValue({ message: "Network Error" })
    setInput("#forgot-password-email", "user@example.com")
    submit()
    await settle()
    expect(container.textContent).toContain("reach the server")
  })
})
