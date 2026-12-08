/**
 * @vitest-environment jsdom
 */
import { beforeEach, describe, expect, it, vi } from "vitest"
import axiosInstance from "./axiosInstance"

vi.mock("./axiosInstance", () => ({ default: { post: vi.fn() } }))

import { loginUser } from "./authApi"

beforeEach(() => vi.clearAllMocks())

describe("Login regression (no OTP)", () => {
  it("posts username and password directly to /auth/login", async () => {
    axiosInstance.post.mockResolvedValue({ status: 200, data: { token: "jwt", username: "u", role: "STUDENT" } })
    const payload = { username: "existing", password: "ExistingPass1" }
    const response = await loginUser(payload)
    expect(axiosInstance.post).toHaveBeenCalledTimes(1)
    expect(axiosInstance.post).toHaveBeenCalledWith("/auth/login", payload)
    expect(response.data.role).toBe("STUDENT")
    expect(JSON.stringify(axiosInstance.post.mock.calls)).not.toContain("otp")
  })

  it("does not call any OTP endpoint during normal login", async () => {
    axiosInstance.post.mockResolvedValue({ status: 200, data: {} })
    await loginUser({ username: "u", password: "p" })
    const urls = axiosInstance.post.mock.calls.map((call) => call[0])
    expect(urls).toEqual(["/auth/login"])
  })
})
