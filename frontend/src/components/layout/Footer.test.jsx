/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

import Footer from "./Footer"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

const originalIntersectionObserver = globalThis.IntersectionObserver
const originalMatchMedia = window.matchMedia

let container = null
let root = null

function setMatchMedia(matches) {
  window.matchMedia = vi.fn().mockImplementation((query) => ({
    matches: query === "(prefers-reduced-motion: reduce)" ? matches : false,
    media: query,
    onchange: null,
    addListener: vi.fn(),
    removeListener: vi.fn(),
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    dispatchEvent: vi.fn(),
  }))
}

async function renderFooter() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)

  await act(async () => {
    root.render(
      <MemoryRouter>
        <Footer />
      </MemoryRouter>,
    )
  })

  return container
}

beforeEach(() => {
  setMatchMedia(false)
})

afterEach(() => {
  if (root) {
    act(() => root.unmount())
    root = null
  }
  if (container) {
    container.remove()
    container = null
  }
  if (originalIntersectionObserver === undefined) {
    delete globalThis.IntersectionObserver
  } else {
    globalThis.IntersectionObserver = originalIntersectionObserver
  }
  if (originalMatchMedia === undefined) {
    delete window.matchMedia
  } else {
    window.matchMedia = originalMatchMedia
  }
})

describe("Footer reveal behavior", () => {
  it("renders visible without IntersectionObserver", async () => {
    delete globalThis.IntersectionObserver
    const c = await renderFooter()

    const footer = c.querySelector("footer.cv-footer")
    expect(footer).toBeTruthy()
    expect(footer.classList.contains("is-visible")).toBe(true)
    expect(c.textContent).toContain("KodingTree")
    expect(c.textContent).toContain("Learn. Practice. Build.")
  })

  it("reveals immediately for prefers-reduced-motion without creating an observer", async () => {
    setMatchMedia(true)
    const observe = vi.fn()
    const disconnect = vi.fn()
    const Observer = vi.fn(function MockIntersectionObserver() {
      this.observe = observe
      this.disconnect = disconnect
    })
    globalThis.IntersectionObserver = Observer

    const c = await renderFooter()

    expect(c.querySelector("footer.cv-footer").classList.contains("is-visible")).toBe(true)
    expect(Observer).not.toHaveBeenCalled()
    expect(observe).not.toHaveBeenCalled()
  })

  it("observes the footer, reveals on intersection, and disconnects", async () => {
    const observe = vi.fn()
    const disconnect = vi.fn()
    let callback = null
    const Observer = vi.fn(function MockIntersectionObserver(cb) {
      callback = cb
      this.observe = observe
      this.disconnect = disconnect
    })
    globalThis.IntersectionObserver = Observer

    const c = await renderFooter()
    const footer = c.querySelector("footer.cv-footer")

    expect(Observer).toHaveBeenCalledTimes(1)
    expect(observe).toHaveBeenCalledWith(footer)
    expect(disconnect).not.toHaveBeenCalled()
    expect(footer.classList.contains("is-visible")).toBe(false)

    await act(async () => {
      callback([{ isIntersecting: false }])
    })
    expect(disconnect).not.toHaveBeenCalled()

    await act(async () => {
      callback([{ isIntersecting: true }])
    })
    expect(disconnect).toHaveBeenCalledTimes(1)
    expect(footer.classList.contains("is-visible")).toBe(true)
  })

  it("disconnects on unmount and ignores late observer callbacks", async () => {
    const disconnect = vi.fn()
    let callback = null
    const Observer = vi.fn(function MockIntersectionObserver(cb) {
      callback = cb
      this.observe = vi.fn()
      this.disconnect = disconnect
    })
    globalThis.IntersectionObserver = Observer

    const c = await renderFooter()
    const footer = c.querySelector("footer.cv-footer")

    act(() => {
      root.unmount()
      root = null
    })
    expect(disconnect).toHaveBeenCalledTimes(1)

    expect(() => callback([{ isIntersecting: true }])).not.toThrow()
    expect(footer.classList.contains("is-visible")).toBe(false)
  })
})
