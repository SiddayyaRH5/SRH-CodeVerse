/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  createTrainerCourse: vi.fn(),
  updateTrainerCourse: vi.fn(),
  getTrainerCourse: vi.fn(),
  navigate: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/trainerCourseApi", () => ({
  createTrainerCourse: mocks.createTrainerCourse,
  updateTrainerCourse: mocks.updateTrainerCourse,
  getTrainerCourse: mocks.getTrainerCourse,
}))

vi.mock("../../context/ToastContext", () => ({
  useToast: () => ({ showToast: mocks.showToast }),
}))

vi.mock("react-router-dom", async () => {
  const actual = await vi.importActual("react-router-dom")
  return { ...actual, useNavigate: () => mocks.navigate }
})

import TrainerCourseForm from "./TrainerCourseForm"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render(path = "/trainer/courses/new") {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route path="/trainer/courses/new" element={<TrainerCourseForm />} />
        <Route path="/trainer/courses/:slug/edit" element={<TrainerCourseForm />} />
      </Routes>
    </MemoryRouter>
  ))
}

function setInput(selector, value) {
  const input = container.querySelector(selector)
  const prototype = input.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
  const setter = Object.getOwnPropertyDescriptor(prototype, "value").set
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
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

beforeEach(() => {
  vi.clearAllMocks()
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("TrainerCourseForm", () => {
  it("creates a course with the authenticated trainer's payload", async () => {
    mocks.createTrainerCourse.mockResolvedValue({ data: { slug: "my-course" } })
    render()
    setInput("#course-slug", "my-course")
    setInput("#course-title", "My Course")
    setInput("#course-shortDescription", "Short summary")
    setInput("#course-category", "Java")
    submit()
    await settle()

    expect(mocks.createTrainerCourse).toHaveBeenCalledTimes(1)
    expect(mocks.createTrainerCourse.mock.calls[0][0]).toMatchObject({
      slug: "my-course",
      title: "My Course",
      shortDescription: "Short summary",
      category: "Java",
      courseType: "FREE",
      price: 0,
    })
    expect(mocks.navigate).toHaveBeenCalledWith("/trainer/courses")
  })

  it("blocks submission when required fields are missing", async () => {
    render()
    submit()
    await settle()
    expect(mocks.createTrainerCourse).not.toHaveBeenCalled()
    expect(container.textContent).toContain("required")
  })

  it("shows the backend error message", async () => {
    mocks.createTrainerCourse.mockRejectedValue({
      response: { data: { message: "A course with this slug already exists" } },
    })
    render()
    setInput("#course-slug", "duplicate")
    setInput("#course-title", "Duplicate")
    setInput("#course-shortDescription", "Short")
    setInput("#course-category", "Java")
    submit()
    await settle()
    expect(container.textContent).toContain("A course with this slug already exists")
  })

  it("loads an existing course for editing", async () => {
    mocks.getTrainerCourse.mockResolvedValue({
      data: {
        slug: "java-foundations",
        title: "Java Foundations",
        shortDescription: "Learn Java",
        category: "Java",
        courseType: "PAID",
        price: 299,
        currency: "INR",
        published: true,
        enrollmentEnabled: true,
      },
    })
    render("/trainer/courses/java-foundations/edit")
    await settle()
    expect(mocks.getTrainerCourse).toHaveBeenCalledWith("java-foundations")
    expect(container.querySelector("#course-title").value).toBe("Java Foundations")
    expect(container.querySelector("#course-slug").disabled).toBe(true)
  })
})
