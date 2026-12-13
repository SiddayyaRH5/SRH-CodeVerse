/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, describe, expect, it } from "vitest"

import JobCard, { safeHttpUrl } from "./JobCard"

globalThis.IS_REACT_ACT_ENVIRONMENT = true

let container
let root

function render(job) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(<MemoryRouter><JobCard job={job} /></MemoryRouter>))
}

const BASE = {
  id: 1, title: "Software Engineer I", companyName: "AiPrise", location: "Bengaluru",
  employmentType: "FULL_TIME", workArrangement: "ON_SITE", experienceCategory: "FRESHER",
  requiredSkills: ["Java"], salaryMin: 600000, salaryMax: 900000, currency: "INR",
}

const ASHBY_URL = "https://jobs.ashbyhq.com/aiprise/3763c791-a387-4078-9ca4-00cbfbf9b1a6/application"
const LEVER_URL = "https://jobs.lever.co/hevodata/4eccaf98-ba19-42ea-b040-e0976d4dadfe"

function applyLink() {
  return [...container.querySelectorAll("a")].find((anchor) => anchor.textContent.includes("Apply"))
}

afterEach(() => {
  act(() => root?.unmount())
  container?.remove()
})

describe("JobCard employer application link", () => {
  it("shows Apply for the AiPrise Ashby URL", () => {
    render({ ...BASE, applyUrl: ASHBY_URL })
    expect(applyLink()).toBeTruthy()
  })

  it("shows Apply for the Hevo Lever URL", () => {
    render({ ...BASE, companyName: "Hevo Data", applyUrl: LEVER_URL })
    expect(applyLink()).toBeTruthy()
  })

  it("links to the exact original employer URL", () => {
    render({ ...BASE, applyUrl: ASHBY_URL })
    expect(applyLink().getAttribute("href")).toBe(ASHBY_URL)
  })

  it("opens in a new tab with noopener noreferrer", () => {
    render({ ...BASE, applyUrl: LEVER_URL })
    const link = applyLink()
    expect(link.getAttribute("target")).toBe("_blank")
    expect(link.getAttribute("rel")).toBe("noopener noreferrer")
  })

  it("hides Apply when the URL is missing", () => {
    render({ ...BASE })
    expect(applyLink()).toBeUndefined()
  })

  it("hides Apply for null and blank URLs", () => {
    render({ ...BASE, applyUrl: null })
    expect(applyLink()).toBeUndefined()
    act(() => root.unmount())
    container.remove()
    render({ ...BASE, applyUrl: "   " })
    expect(applyLink()).toBeUndefined()
  })

  it("hides Apply for malformed URLs", () => {
    render({ ...BASE, applyUrl: "not a url" })
    expect(applyLink()).toBeUndefined()
  })

  it("rejects javascript:, data: and file: URLs", () => {
    for (const unsafe of ["javascript:alert(1)", "data:text/html,<b>x</b>", "file:///etc/passwd"]) {
      act(() => root.unmount())
      container.remove()
      render({ ...BASE, applyUrl: unsafe })
      expect(applyLink()).toBeUndefined()
    }
    expect(safeHttpUrl("javascript:alert(1)")).toBeNull()
    expect(safeHttpUrl("https://jobs.lever.co/hevodata/1")).toBe("https://jobs.lever.co/hevodata/1")
  })

  it("renders the correct experience category badges", () => {
    const cases = [
      ["FRESHER", "Fresher"],
      ["JUNIOR", "Junior"],
      ["EXPERIENCE_NOT_SPECIFIED", "Experience not specified"],
      ["EXPERIENCED", "Experienced"],
    ]
    for (const [value, label] of cases) {
      act(() => root.unmount())
      container.remove()
      render({ ...BASE, experienceCategory: value })
      expect(container.textContent).toContain(label)
    }
  })

  it("keeps the existing card content intact", () => {
    render({ ...BASE, applyUrl: LEVER_URL })
    expect(container.textContent).toContain("Software Engineer I")
    expect(container.textContent).toContain("AiPrise")
    expect(container.textContent).toContain("Bengaluru")
    expect(container.textContent).toContain("Full Time")
    expect(container.textContent).toContain("INR")
    expect(container.textContent).toContain("View job")
    expect(container.querySelector('a[href="/jobs/1"]')).toBeTruthy()
  })
})
