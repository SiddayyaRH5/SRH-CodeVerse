import { describe, expect, it, vi } from "vitest"
import { runOptimisticToggle } from "./optimisticToggle"

describe("runOptimisticToggle", () => {
  it("flips state immediately and reconciles with server response", async () => {
    const applied = []
    const result = await runOptimisticToggle({
      currentValue: false,
      apply: (val) => applied.push(val),
      request: () => Promise.resolve({ data: { bookmarked: true } }),
    })

    expect(applied).toEqual([true, true])
    expect(result).toEqual({ ok: true, value: true })
  })

  it("reconciles with authoritative server value if different from optimistic guess", async () => {
    const applied = []
    const result = await runOptimisticToggle({
      currentValue: false,
      apply: (val) => applied.push(val),
      request: () => Promise.resolve({ data: { bookmarked: false } }),
    })

    expect(applied).toEqual([true, false])
    expect(result).toEqual({ ok: true, value: false })
  })

  it("rolls back to previous value and returns error on failure", async () => {
    const failure = new Error("network down")
    const applied = []
    const request = vi.fn(() => Promise.reject(failure))

    const result = await runOptimisticToggle({
      currentValue: true,
      apply: (val) => applied.push(val),
      request,
    })

    expect(request).toHaveBeenCalledTimes(1)
    expect(applied).toEqual([false, true])
    expect(result.ok).toBe(false)
    expect(result.value).toBe(true)
    expect(result.error).toBe(failure)
  })
})
