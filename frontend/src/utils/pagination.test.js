import { describe, expect, it } from "vitest"
import { clampPageSize, paginateItems } from "./pagination"

describe("pagination helpers", () => {
  it("clamps invalid and oversized page sizes", () => {
    expect(clampPageSize(0, 12, 50)).toBe(12)
    expect(clampPageSize(-5, 12, 50)).toBe(12)
    expect(clampPageSize(999, 12, 50)).toBe(50)
    expect(clampPageSize(12.9, 20, 50)).toBe(12)
  })

  it("slices pages accurately and clamps out-of-range page numbers", () => {
    const items = Array.from({ length: 25 }, (_, i) => i + 1)

    const p0 = paginateItems(items, 0, 12)
    expect(p0.items).toEqual([1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12])
    expect(p0.total).toBe(25)
    expect(p0.totalPages).toBe(3)
    expect(p0.page).toBe(0)

    const pLast = paginateItems(items, 99, 12)
    expect(pLast.items).toEqual([25])
    expect(pLast.page).toBe(2)

    const pNeg = paginateItems(items, -3, 12)
    expect(pNeg.page).toBe(0)
  })

  it("handles empty arrays safely", () => {
    expect(paginateItems([], 2, 12)).toEqual({
      items: [],
      page: 0,
      size: 12,
      total: 0,
      totalPages: 0,
    })
  })
})
