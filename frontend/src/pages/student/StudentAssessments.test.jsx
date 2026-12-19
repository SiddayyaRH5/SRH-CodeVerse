/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter, Route, Routes } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"

const mocks = vi.hoisted(() => ({
  listStudentAssessments: vi.fn(),
  getStudentAssessment: vi.fn(),
  startAssessmentAttempt: vi.fn(),
  saveAssessmentAnswer: vi.fn(),
  submitAssessmentAttempt: vi.fn(),
  getStudentAssessmentResults: vi.fn(),
  showToast: vi.fn(),
}))

vi.mock("../../api/assessmentApi", () => ({
  listStudentAssessments: mocks.listStudentAssessments,
  getStudentAssessment: mocks.getStudentAssessment,
  startAssessmentAttempt: mocks.startAssessmentAttempt,
  saveAssessmentAnswer: mocks.saveAssessmentAnswer,
  submitAssessmentAttempt: mocks.submitAssessmentAttempt,
  getStudentAssessmentResults: mocks.getStudentAssessmentResults,
}))
vi.mock("../../context/ToastContext", () => ({ useToast: () => ({ showToast: mocks.showToast }) }))

import StudentAssessments from "./StudentAssessments"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

const SUMMARY = {
  id: 1, title: "Java Quiz", description: "Basics", totalMarks: 5, passingMarks: 3,
  durationMinutes: 20, maxAttempts: 1, attemptsUsed: 0, availability: "OPEN", canStart: true,
}
const ATTEMPT = {
  id: 10, assessmentId: 1, assessmentTitle: "Java Quiz", attemptNumber: 1, status: "IN_PROGRESS",
  deadlineAt: new Date(Date.now() + 10 * 60 * 1000).toISOString(),
  questions: [{ id: 100, type: "SINGLE_CHOICE", prompt: "Capital of France?", options: ["Paris", "Rome"], marks: 5, displayOrder: 0 }],
  savedAnswers: [],
}
const RESULT = {
  attemptId: 10, attemptNumber: 1, status: "GRADED", score: 5, totalMarks: 5, percentage: 100,
  passed: true, gradingStatus: "AUTO_GRADED", resultsVisible: true,
  answers: [{ questionId: 100, prompt: "Capital of France?", type: "SINGLE_CHOICE", options: ["Paris", "Rome"],
    selectedOptions: ["Paris"], correct: true, marksAwarded: 5, marks: 5, correctAnswer: ["Paris"], explanation: "Paris", feedback: "Well done" }],
}

function render() {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter initialEntries={["/courses/java-foundations/assessments"]}>
      <Routes>
        <Route path="/courses/:slug/assessments" element={<StudentAssessments />} />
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

beforeEach(() => {
  vi.clearAllMocks()
  mocks.listStudentAssessments.mockResolvedValue({ data: [SUMMARY] })
  mocks.getStudentAssessment.mockResolvedValue({ data: SUMMARY })
  mocks.getStudentAssessmentResults.mockResolvedValue({ data: [] })
  mocks.startAssessmentAttempt.mockResolvedValue({ data: ATTEMPT })
  mocks.saveAssessmentAnswer.mockResolvedValue({ data: {} })
  mocks.submitAssessmentAttempt.mockResolvedValue({ data: RESULT })
})

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
  vi.restoreAllMocks()
})

describe("StudentAssessments", () => {
  it("lists published assessments", async () => {
    render()
    await settle()
    expect(mocks.listStudentAssessments).toHaveBeenCalledWith("java-foundations")
    expect(container.textContent).toContain("Java Quiz")
    expect(container.textContent).toContain("OPEN")
  })

  it("shows the empty state", async () => {
    mocks.listStudentAssessments.mockResolvedValue({ data: [] })
    render()
    await settle()
    expect(container.textContent).toContain("No assessments yet")
  })

  it("starts an attempt and shows the question, navigator and timer", async () => {
    render()
    await settle()
    clickByText("Java Quiz", false)
    await settle()
    clickByText("Start attempt")
    await settle()
    expect(mocks.startAssessmentAttempt).toHaveBeenCalledWith("java-foundations", 1)
    expect(container.textContent).toContain("Capital of France?")
    expect(container.querySelector('[aria-label="Question navigator"]')).not.toBeNull()
    expect(container.querySelector('[aria-label="Time remaining"]')).not.toBeNull()
  })

  it("saves the selected answer", async () => {
    render()
    await settle()
    clickByText("Java Quiz", false)
    await settle()
    clickByText("Start attempt")
    await settle()
    act(() => container.querySelector('input[type="radio"]').dispatchEvent(new MouseEvent("click", { bubbles: true })))
    clickByText("Save answer")
    await settle()
    expect(mocks.saveAssessmentAnswer).toHaveBeenCalledWith("java-foundations", 1, 10, {
      questionId: 100, selectedOptions: ["Paris"], answerText: "", markedForReview: false,
    })
  })

  it("submits after confirmation and renders the result", async () => {
    render()
    await settle()
    clickByText("Java Quiz", false)
    await settle()
    clickByText("Start attempt")
    await settle()
    clickByText("Submit assessment")
    const dialog = container.querySelector('[role="dialog"]')
    act(() => dialog.querySelectorAll("button")[1].dispatchEvent(new MouseEvent("click", { bubbles: true })))
    await settle()
    expect(mocks.submitAssessmentAttempt).toHaveBeenCalledWith("java-foundations", 1, 10)
    expect(container.textContent).toContain("Attempt result")
    expect(container.textContent).toContain("100%")
    expect(container.textContent).toContain("Passed")
    expect(container.textContent).toContain("Well done")
  })
})
