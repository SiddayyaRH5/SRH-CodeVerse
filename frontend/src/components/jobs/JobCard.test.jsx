/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, describe, expect, it } from "vitest"
import JobCard from "./JobCard"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render(job) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(
    <MemoryRouter><JobCard job={job} /></MemoryRouter>,
  ))
}

const JOB = {
  id: 7,
  title: "Backend Engineer",
  companyName: "Acme",
  location: "Remote",
  employmentType: "FULL_TIME",
  workArrangement: "REMOTE",
  experienceRequirement: "0-2 years",
  requiredSkills: ["Java", "Spring"],
  salaryMin: 1000000,
  salaryMax: 2000000,
  currency: "INR",
  applicationDeadline: "2026-12-31T00:00:00",
}

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("JobCard", () => {
  it("renders the core job facts and links to the detail page", () => {
    render(JOB)
    expect(container.textContent).toContain("Backend Engineer")
    expect(container.textContent).toContain("Acme")
    expect(container.textContent).toContain("Java")
    expect(container.textContent).toContain("Full Time")
    expect(container.textContent).toContain("INR")
    expect(container.querySelector('a[href="/jobs/7"]')).not.toBeNull()
  })

  it("shows a graceful fallback when salary is not disclosed", () => {
    render({ ...JOB, salaryMin: null, salaryMax: null })
    expect(container.textContent).toContain("Not disclosed")
  })

  it("falls back to a company initial when no logo is provided", () => {
    render(JOB)
    expect(container.textContent).toContain("A")
    expect(container.querySelector("img")).toBeNull()
  })
})
