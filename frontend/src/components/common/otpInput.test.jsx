/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"
import OtpInput from "./OtpInput"

let container
let root

function render(inputProps = {}) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  const onChange = vi.fn()
  act(() => root.render(<OtpInput value="" onChange={onChange} {...inputProps} />))
  return onChange
}

function type(input, value) {
  const setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, "value").set
  act(() => {
    setter.call(input, value)
    input.dispatchEvent(new Event("input", { bubbles: true }))
  })
}

beforeEach(() => { globalThis.IS_REACT_ACT_ENVIRONMENT = true })

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("OtpInput", () => {
  it("renders six numeric inputs and focuses the first", () => {
    render()
    const inputs = container.querySelectorAll("input")
    expect(inputs.length).toBe(6)
    expect(inputs[0].getAttribute("inputmode")).toBe("numeric")
    expect(document.activeElement).toBe(inputs[0])
  })

  it("auto-advances and emits digits", () => {
    const onChange = render()
    const inputs = container.querySelectorAll("input")
    type(inputs[0], "1")
    expect(onChange).toHaveBeenCalledWith("1")
    expect(document.activeElement).toBe(inputs[1])
  })

  it("accepts a pasted six-digit code", () => {
    const onChange = render()
    const paste = new Event("paste", { bubbles: true, cancelable: true })
    Object.defineProperty(paste, "clipboardData", { value: { getData: () => "12 34-56" } })
    act(() => container.querySelectorAll("input")[0].dispatchEvent(paste))
    expect(onChange).toHaveBeenCalledWith("123456")
  })

  it("moves back on Backspace from an empty digit", () => {
    const onChange = render({ value: "12" })
    const inputs = container.querySelectorAll("input")
    act(() => {
      inputs[2].dispatchEvent(new KeyboardEvent("keydown", { key: "Backspace", bubbles: true }))
    })
    expect(onChange).toHaveBeenCalledWith("1")
    expect(document.activeElement).toBe(inputs[1])
  })

  it("rejects non-numeric characters", () => {
    const onChange = render()
    type(container.querySelectorAll("input")[0], "a1")
    expect(onChange).toHaveBeenCalledWith("1")
  })
})
