/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"
import { useDebouncedValue } from "./useDebouncedValue"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function Probe({ value, delay }) {
  const debounced = useDebouncedValue(value, delay)
  return <span data-testid="debounced">{debounced}</span>
}

beforeEach(() => {
  vi.useFakeTimers()
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
})

afterEach(() => {
  act(() => {
    root?.unmount()
  })
  container?.remove()
  container = null
  root = null
  vi.useRealTimers()
})

describe("useDebouncedValue", () => {
  it("returns the initial value immediately and delays updates", () => {
    act(() => {
      root.render(<Probe value="java" delay={350} />)
    })
    expect(container.textContent).toBe("java")

    act(() => {
      root.render(<Probe value="spring" delay={350} />)
    })
    expect(container.textContent).toBe("java")

    act(() => {
      vi.advanceTimersByTime(349)
    })
    expect(container.textContent).toBe("java")

    act(() => {
      vi.advanceTimersByTime(1)
    })
    expect(container.textContent).toBe("spring")
  })

  it("resets the timer when value changes rapidly", () => {
    act(() => {
      root.render(<Probe value="" delay={300} />)
    })

    act(() => {
      root.render(<Probe value="a" delay={300} />)
    })
    act(() => {
      vi.advanceTimersByTime(200)
    })

    act(() => {
      root.render(<Probe value="ab" delay={300} />)
    })
    act(() => {
      vi.advanceTimersByTime(200)
    })
    expect(container.textContent).toBe("")

    act(() => {
      vi.advanceTimersByTime(100)
    })
    expect(container.textContent).toBe("ab")
  })
})
