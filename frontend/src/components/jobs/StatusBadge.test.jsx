/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { afterEach, describe, expect, it } from "vitest"
import StatusBadge from "./StatusBadge"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render(status) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(<StatusBadge status={status} />))
}

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("StatusBadge", () => {
  it("humanizes underscore-separated statuses", () => {
    render("INTERVIEW_SCHEDULED")
    expect(container.textContent).toContain("INTERVIEW SCHEDULED")
  })

  it("renders nothing for a missing status", () => {
    render(null)
    expect(container.textContent).toBe("")
  })

  it("falls back gracefully for unknown statuses", () => {
    render("SOMETHING_NEW")
    expect(container.textContent).toContain("SOMETHING NEW")
  })
})
