/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  listTrainerAssessments: vi.fn(),
  createTrainerAssessment: vi.fn(),
  listAssessmentQuestions: vi.fn(),
  getAssessmentResults: vi.fn(),
  addAssessmentQuestion: vi.fn(),
  updateTrainerAssessment: vi.fn(),
  publishTrainerAssessment: vi.fn(),
  archiveTrainerAssessment: vi.fn(),
  deleteAssessmentQuestion: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/assessmentApi", () => ({
  listTrainerAssessments: mocks.listTrainerAssessments,
  createTrainerAssessment: mocks.createTrainerAssessment,
  listAssessmentQuestions: mocks.listAssessmentQuestions,
  getAssessmentResults: mocks.getAssessmentResults,
  addAssessmentQuestion: mocks.addAssessmentQuestion,
  updateTrainerAssessment: mocks.updateTrainerAssessment,
  publishTrainerAssessment: mocks.publishTrainerAssessment,
  archiveTrainerAssessment: mocks.archiveTrainerAssessment,
  deleteAssessmentQuestion: mocks.deleteAssessmentQuestion,
}))
vi.mock("../../context/ToastContext", () => ({ useToast: () => ({ showToast: mocks.showToast }) }))

import TrainerAssessments from "./TrainerAssessments"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

const ASSESSMENT = {
  id: 1, title: "Java Quiz", description: "Basics", status: "DRAFT", durationMinutes: 20,
  passingMarks: 3, totalMarks: 5, maxAttempts: 1, questionCount: 1, attemptCount: 0,
}

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/trainer/courses/java-foundations/assessments"]}>
      <Routes>
        <Route path="/trainer/courses/:slug/assessments" element={<TrainerAssessments />} />
      </Routes>
    </MemoryRouter>
  ))
}

async function settle() {
  await act(async () => {
    await Promise.resolve()
    await Promise.resolve()
    await new Promise((resolve) => setTimeout(resolve, 0))
  })
}

function clickByText(text, exact = true) {
  const element = [...container.querySelectorAll("button")].find((candidate) =>
    exact ? candidate.textContent.trim() === text : candidate.textContent.includes(text))
  act(() => element.dispatchEvent(new MouseEvent("click", { bubbles: true })))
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

function submitForm() {
  act(() => container.querySelector("form").dispatchEvent(new Event("submit", { bubbles: true, cancelable: true })))
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.listTrainerAssessments.mockResolvedValue({ data: [ASSESSMENT] })
  mocks.createTrainerAssessment.mockResolvedValue({ data: {} })
  mocks.listAssessmentQuestions.mockResolvedValue({ data: [{ id: 50, prompt: "Q1", type: "TRUE_FALSE", marks: 1, correctAnswer: ["True"] }] })
  mocks.getAssessmentResults.mockResolvedValue({ data: { totalAttempts: 0, submittedAttempts: 0, averageScore: 0, passPercentage: 0, highestScore: 0, lowestScore: 0 } })
  mocks.addAssessmentQuestion.mockResolvedValue({ data: {} })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("TrainerAssessments", () => {
  it("lists trainer assessments", async () => {
    render()
    await settle()
    expect(mocks.listTrainerAssessments).toHaveBeenCalledWith("java-foundations")
    expect(container.textContent).toContain("Java Quiz")
    expect(container.textContent).toContain("DRAFT")
  })

  it("creates an assessment with numeric configuration", async () => {
    render()
    await settle()
    clickByText("+ Create assessment")
    setInput("#assessment-title", "New quiz")
    setInput("#assessment-description", "Description")
    submitForm()
    await settle()
    expect(mocks.createTrainerAssessment).toHaveBeenCalledWith("java-foundations", expect.objectContaining({
      title: "New quiz", description: "Description", durationMinutes: 20, passingMarks: 5, maxAttempts: 1,
    }))
  })

  it("adds a question to the selected assessment", async () => {
    render()
    await settle()
    clickByText("Java Quiz", false)
    await settle()
    expect(container.textContent).toContain("Questions (1)")
    clickByText("+ Add question")
    setInput("#question-prompt", "Is Java compiled?")
    setInput("#question-answer", "True")
    submitForm()
    await settle()
    expect(mocks.addAssessmentQuestion).toHaveBeenCalledWith("java-foundations", 1, expect.objectContaining({
      type: "SINGLE_CHOICE", prompt: "Is Java compiled?", correctAnswer: ["True"], marks: 1,
    }))
  })

  it("shows the API error", async () => {
    mocks.listTrainerAssessments.mockRejectedValue({ response: { data: { message: "You do not have access to this course" } } })
    render()
    await settle()
    expect(container.textContent).toContain("You do not have access to this course")
  })
})
