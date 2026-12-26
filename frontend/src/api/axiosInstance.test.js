/**
 * @vitest-environment jsdom
 */
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

import {
  isPublicAuthRequest,
  isVolatileGetRequest,
  notifyUnauthorized,
  setUnauthorizedHandler,
} from "./axiosInstance"
import { clearCache } from "../utils/cache"

describe("axiosInstance 401 handling", () => {
  let handler

  beforeEach(async () => {
    localStorage.clear()
    clearCache()
    handler = vi.fn()
    setUnauthorizedHandler(handler)
    // The module-level guard releases after ~1s; wait it out so tests are independent.
    await new Promise((resolve) => setTimeout(resolve, 1100))
  })

  afterEach(() => {
    setUnauthorizedHandler(null)
    vi.useRealTimers()
  })

  it("treats login/register/oauth endpoints as public auth requests", () => {
    expect(isPublicAuthRequest("/auth/login")).toBe(true)
    expect(isPublicAuthRequest("/auth/register")).toBe(true)
    expect(isPublicAuthRequest("/auth/oauth/exchange-code")).toBe(true)
    expect(isPublicAuthRequest("/auth/login/oauth2/google")).toBe(true)
    expect(isPublicAuthRequest("/auth/trainer-invitations/validate")).toBe(true)
    expect(isPublicAuthRequest("/auth/trainer-invitations/accept")).toBe(true)
    expect(isPublicAuthRequest("/student/dashboard")).toBe(false)
    expect(isPublicAuthRequest("/problems")).toBe(false)
  })

  it("bypasses GET cache for admin, trainer, permission, audit, invitation, and announcement routes", () => {
    expect(isVolatileGetRequest("/admin/dashboard/overview")).toBe(true)
    expect(isVolatileGetRequest("/admin/courses?status=ALL")).toBe(true)
    expect(isVolatileGetRequest("/trainer/dashboard/overview")).toBe(true)
    expect(isVolatileGetRequest("/trainer/courses/java/cohorts")).toBe(true)
    expect(isVolatileGetRequest("/trainer/jobs")).toBe(true)
    expect(isVolatileGetRequest("/admin/trainers/1/permissions")).toBe(true)
    expect(isVolatileGetRequest("/audit-logs")).toBe(true)
    expect(isVolatileGetRequest("/announcements")).toBe(true)
    expect(isVolatileGetRequest("/seats/availability")).toBe(true)
    expect(isVolatileGetRequest("/submissions/my")).toBe(true)
    expect(isVolatileGetRequest("/courses/java-mastery/progress")).toBe(true)
    // Public catalog/content routes remain cacheable
    expect(isVolatileGetRequest("/courses")).toBe(false)
    expect(isVolatileGetRequest("/courses/java-mastery")).toBe(false)
    expect(isVolatileGetRequest("/problems/two-sum")).toBe(false)
  })

  it("clears stored credentials and calls the registered handler", () => {
    localStorage.setItem("srhcodeverse_token", "t")
    localStorage.setItem("srhcodeverse_username", "u")
    localStorage.setItem("srhcodeverse_role", "STUDENT")

    notifyUnauthorized()

    expect(localStorage.getItem("srhcodeverse_token")).toBeNull()
    expect(localStorage.getItem("srhcodeverse_username")).toBeNull()
    expect(localStorage.getItem("srhcodeverse_role")).toBeNull()
    expect(handler).toHaveBeenCalledTimes(1)
  })

  it("handles concurrent 401s with a single logout/redirect", () => {
    notifyUnauthorized()
    notifyUnauthorized()
    notifyUnauthorized()
    expect(handler).toHaveBeenCalledTimes(1)
  })

  it("releases the guard after the short window", async () => {
    vi.useFakeTimers()
    notifyUnauthorized()
    expect(handler).toHaveBeenCalledTimes(1)

    vi.advanceTimersByTime(1100)
    notifyUnauthorized()
    expect(handler).toHaveBeenCalledTimes(2)
  })

  it("does nothing when no handler is registered", () => {
    setUnauthorizedHandler(null)
    expect(() => notifyUnauthorized()).not.toThrow()
  })
})
