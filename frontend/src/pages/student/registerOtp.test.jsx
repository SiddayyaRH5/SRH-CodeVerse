/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  requestRegistrationOtp: vi.fn(),
  verifyRegistrationOtp: vi.fn(),
  resendRegistrationOtp: vi.fn(),
  navigate: vi.fn(),
}))

vi.mock("../../api/otpApi", async () => {
  const actual = await vi.importActual("../../api/otpApi")
  return {
    ...actual,
    requestRegistrationOtp: mocks.requestRegistrationOtp,
    verifyRegistrationOtp: mocks.verifyRegistrationOtp,
    resendRegistrationOtp: mocks.resendRegistrationOtp,
  }
})

vi.mock("../../api/authApi", () => ({
  OAUTH_INITIATION_URLS: { google: "https://example.test/google", github: "https://example.test/github" },
  getOAuthProviders: vi.fn(async () => ({})),
  registerUser: vi.fn(),
  loginUser: vi.fn(),
}))

vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom")
  return { ...actual, useNavigate: () => mocks.navigate }
})

import Register from "./Register"
import { AuthProvider } from "../../context/AuthContext"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter><AuthProvider><Register /></AuthProvider></MemoryRouter>
  ))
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
  await act(async () => { await Promise.resolve(); await Promise.resolve() })
}

async function reachOtpStep() {
  mocks.requestRegistrationOtp.mockResolvedValue({
    status: 202,
    data: { message: "We sent a verification code to your email address.", expiresInSeconds: 300 },
  })
  setInput("#register-username", "newuser")
  setInput("#register-email", "newuser@example.com")
  setInput("#register-password", "StrongPass1")
  submit()
  await settle()
}

async function enterOtp(code = "123456") {
  for (let i = 0; i < 6; i++) setInput(`#otp-${i}`, code[i])
}

beforeEach(() => {
  vi.clearAllMocks()
  localStorage.clear()
  vi.spyOn(console, "error").mockImplementation(() => {})
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("Registration email OTP", () => {
  it("handles HTTP 202 by showing the OTP screen without logging in", async () => {
    render()
    await reachOtpStep()
    expect(mocks.requestRegistrationOtp).toHaveBeenCalledWith({
      username: "newuser", email: "newuser@example.com", password: "StrongPass1",
    })
    expect(container.textContent).toContain("Enter your verification code")
    expect(container.textContent).toContain("newuser@example.com")
    expect(localStorage.getItem("srhcodeverse_token")).toBeNull()
  })

  it("shows Verify Email action and blocks resend during the cooldown", async () => {
    render()
    await reachOtpStep()
    expect(container.textContent).toContain("Verify Email")
    expect(container.textContent).toContain("Resend in 60s")
    const button = [...container.querySelectorAll("button")].find((b) => b.textContent.includes("Resend"))
    expect(button.disabled).toBe(true)
    act(() => button.click())
    await settle()
    expect(mocks.resendRegistrationOtp).not.toHaveBeenCalled()
  })

  it("returns to the registration form from the OTP screen", async () => {
    render()
    await reachOtpStep()
    const back = [...container.querySelectorAll("button")].find((b) => b.textContent.includes("Back to registration"))
    expect(back).toBeTruthy()
    act(() => back.click())
    await settle()
    expect(container.querySelector("#register-username")).toBeTruthy()
    expect(container.textContent).not.toContain("Enter your verification code")
  })

  it("prevents duplicate registration submissions while a request is pending", async () => {
    render()
    mocks.requestRegistrationOtp.mockReturnValue(new Promise(() => {}))
    setInput("#register-username", "newuser")
    setInput("#register-email", "newuser@example.com")
    setInput("#register-password", "StrongPass1")
    submit()
    submit()
    await settle()
    expect(mocks.requestRegistrationOtp).toHaveBeenCalledTimes(1)
  })

  it("shows a safe network error when the backend is unavailable", async () => {
    render()
    mocks.requestRegistrationOtp.mockRejectedValue({ message: "Network Error" })
    setInput("#register-username", "newuser")
    setInput("#register-email", "newuser@example.com")
    setInput("#register-password", "StrongPass1")
    submit()
    await settle()
    expect(container.textContent).toContain("reach the server")
    expect(container.textContent).not.toContain("Enter your verification code")
  })

  it("stores AuthResponse and redirects after correct OTP", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    mocks.verifyRegistrationOtp.mockResolvedValue({
      status: 200,
      data: { token: "jwt-token", username: "newuser", role: "STUDENT" },
    })
    submit()
    await settle()
    expect(mocks.verifyRegistrationOtp).toHaveBeenCalledWith({
      email: "newuser@example.com", otp: "123456",
    })
    expect(localStorage.getItem("srhcodeverse_token")).toBe("jwt-token")
    expect(localStorage.getItem("srhcodeverse_username")).toBe("newuser")
    expect(localStorage.getItem("srhcodeverse_role")).toBe("STUDENT")
    expect(mocks.navigate).toHaveBeenCalledWith("/dashboard")
  })

  it("shows invalid and expired OTP feedback without storing a token", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    mocks.verifyRegistrationOtp.mockRejectedValueOnce({
      response: { status: 400, data: { message: "That code is incorrect" } },
    })
    submit()
    await settle()
    expect(container.textContent).toContain("incorrect")
    expect(localStorage.getItem("srhcodeverse_token")).toBeNull()
  })

  it("does not store the OTP anywhere in browser storage", async () => {
    render()
    await reachOtpStep()
    await enterOtp()
    for (let i = 0; i < localStorage.length; i++) {
      const key = localStorage.key(i)
      expect(localStorage.getItem(key)).not.toContain("123456")
    }
  })
})
