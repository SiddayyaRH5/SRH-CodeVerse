/**
 * @vitest-environment jsdom
 */
import { beforeEach, describe, expect, it, vi } from "vitest"
import axiosInstance from "./axiosInstance"

vi.mock("./axiosInstance", () => ({ default: { post: vi.fn() } }))

import {
  requestRegistrationOtp,
  verifyRegistrationOtp,
  resendRegistrationOtp,
  initiateRecovery,
  resendRecoveryOtp,
  completeRecovery,
  mapOtpError,
} from "./otpApi"

beforeEach(() => vi.clearAllMocks())

describe("OTP API contract", () => {
  it("posts registration details to the challenge endpoint", async () => {
    axiosInstance.post.mockResolvedValue({ status: 202, data: { message: "sent", expiresInSeconds: 300 } })
    const payload = { username: "u", email: "u@example.test", password: "StrongPass1" }
    const response = await requestRegistrationOtp(payload)
    expect(axiosInstance.post).toHaveBeenCalledWith("/auth/register", payload, { skipCache: true })
    expect(response.status).toBe(202)
  })

  it("verifies registration with email and OTP", async () => {
    axiosInstance.post.mockResolvedValue({ status: 200, data: { token: "jwt", username: "u", role: "STUDENT" } })
    await verifyRegistrationOtp({ email: "u@example.test", otp: "123456" })
    expect(axiosInstance.post).toHaveBeenCalledWith("/auth/otp/verify",
      { email: "u@example.test", otp: "123456" }, { skipCache: true })
  })

  it("uses the exact recovery endpoints and payloads", async () => {
    axiosInstance.post.mockResolvedValue({ status: 202, data: {} })
    await resendRegistrationOtp({ email: "u@example.test" })
    await initiateRecovery({ email: "u@example.test" })
    await resendRecoveryOtp({ email: "u@example.test" })
    await completeRecovery({ email: "u@example.test", otp: "123456", newPassword: "NewPass1" })
    expect(axiosInstance.post.mock.calls.map((c) => c[0])).toEqual([
      "/auth/otp/resend", "/auth/recovery/initiate", "/auth/recovery/resend", "/auth/recovery/complete",
    ])
  })

  it("maps safe backend errors to user-friendly messages", () => {
    expect(mapOtpError({ response: { status: 429 } })).toContain("wait")
    expect(mapOtpError({ response: { status: 503, data: { message: "Email verification is not configured" } } }))
      .toContain("not configured")
    expect(mapOtpError({ response: { status: 400, data: { message: "This code has expired" } } }))
      .toContain("expired")
    expect(mapOtpError({ response: { status: 400, data: { message: "That code is incorrect" } } }))
      .toContain("incorrect")
    expect(mapOtpError({ response: { status: 409 } })).toContain("already registered")
    expect(mapOtpError({ message: "Network Error" })).toContain("server")
  })
})
