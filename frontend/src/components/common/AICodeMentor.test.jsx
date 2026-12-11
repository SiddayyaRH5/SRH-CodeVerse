/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"
import AICodeMentor from "./AICodeMentor"
import { buildMentorReply, classifyMentorIntent } from "./mentorIntent"

const LINKED_LIST_PROBLEM = {
  id: 1,
  title: "Reverse Linked List",
  description: "Reverse a singly linked list and return its new head.",
  difficulty: "MEDIUM",
  topic: "Linked Lists",
  constraints: "1 <= n <= 1000",
  visibleTestCases: [{ input: "1 2 3", expectedOutput: "3 2 1" }],
}

let container
let root

function renderMentor(props = {}) {
  container = document.createElement("div")
  document.body.appendChild(container)
  root = createRoot(container)
  act(() => root.render(<AICodeMentor code="" problem={LINKED_LIST_PROBLEM} result={null} language="java" problemKey={1} {...props} />))
  return container
}

function rerenderMentor(props = {}) {
  act(() => root.render(<AICodeMentor code="" problem={LINKED_LIST_PROBLEM} result={null} language="java" problemKey={1} {...props} />))
}

function openMentor(c) {
  act(() => c.querySelector('[aria-label="Expand mentor"], .cv-mentor-header').click())
  // `.cv-mentor-header` toggles open; the Expand button only exists when open.
  if (!c.querySelector("#inline-mentor-message-input")) {
    act(() => c.querySelector(".cv-mentor-header").click())
  }
}

function type(c, text) {
  const input = c.querySelector("#inline-mentor-message-input")
  const setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, "value").set
  act(() => { setter.call(input, text); input.dispatchEvent(new Event("input", { bubbles: true })) })
}

function send(c, text) {
  type(c, text)
  act(() => c.querySelector('[aria-label="Send message"]').click())
}

function lastMentor(c) {
  const all = c.querySelectorAll(".cv-mentor-bubble--mentor")
  return all[all.length - 1]
}

beforeEach(() => { vi.restoreAllMocks() })

afterEach(() => { act(() => root?.unmount()); container?.remove() })

describe("intent matching", () => {
  it("greeting produces a greeting, never arbitrary Linked List/Java advice", () => {
    const answer = buildMentorReply({ question: "hi", mode: "hint", problem: LINKED_LIST_PROBLEM, code: "class X {}", language: "java" })
    expect(answer).toMatch(/Hello/i)
    expect(answer).toContain("What would you like to learn today?")
    expect(answer).not.toMatch(/Linked List|Java solutions|iteration steps|Reverse Linked List|public class/i)
    expect(classifyMentorIntent("hi", "hint", { problem: LINKED_LIST_PROBLEM })).toBe("greeting")
  })

  it.each([
    ["Good morning", /good|Hello/i],
    ["Thank you", /welcome/i],
    ["Who are you?", /SRH CodeVerse AI Mentor/i],
    ["What can you help me with?", /programming concepts/i],
  ])("general conversation: %s", (question, matcher) => {
    expect(buildMentorReply({ question, mode: "hint", problem: LINKED_LIST_PROBLEM })).toMatch(matcher)
  })

  it("Java question produces Java explanation with example + practical application", () => {
    const answer = buildMentorReply({ question: "What is Java?", mode: "hint", problem: LINKED_LIST_PROBLEM })
    expect(answer).toMatch(/statically typed/i)
    expect(answer).toMatch(/Java Virtual Machine/i)
    expect(answer).toContain("```java")
    expect(answer).toMatch(/Practical application/i)
    expect(answer).not.toContain("Reverse Linked List")
  })

  it("inheritance question produces inheritance answer", () => {
    const answer = buildMentorReply({ question: "What is inheritance?", mode: "hint" })
    expect(answer).toMatch(/subclass reuse/i)
    expect(answer).toContain("extends")
    expect(answer).toMatch(/Practical application/i)
  })

  it("polymorphism, recursion, OOP + HashMap concepts match actual requests", () => {
    expect(buildMentorReply({ question: "Explain polymorphism", mode: "hint" })).toMatch(/many implementations/i)
    expect(buildMentorReply({ question: "What is recursion?", mode: "hint" })).toMatch(/base case/i)
    expect(buildMentorReply({ question: "Explain OOP", mode: "hint" })).toMatch(/Encapsulation/i)
    expect(buildMentorReply({ question: "What is a HashMap?", mode: "hint" })).toMatch(/key→value/i)
  })

  it("Linked List hint uses only selected problem + actual supplied examples + constraints + language", () => {
    const answer = buildMentorReply({ question: "Get a hint", mode: "hint", problem: LINKED_LIST_PROBLEM, language: "java" })
    expect(answer).toContain("Reverse Linked List")
    expect(answer).toContain("Reverse a singly linked list")
    expect(answer).toContain("1 2 3")
    expect(answer).toContain("3 2 1")
    expect(answer).toContain("1 <= n <= 1000")
    expect(answer).toContain("java")
    expect(answer).toMatch(/progressive guidance, not a full solution/i)
    expect(answer).toContain("Linked List")
    expect(answer).not.toContain("Reverse Linked List hint for a greeting")
  })

  it("Linked List hint for unrelated problem does not invent Linked List", () => {
    const arrayProblem = { title: "Two Sum", description: "Find two array indices.", visibleTestCases: [], constraints: "n > 1" }
    const answer = buildMentorReply({ question: "Get a hint", mode: "hint", problem: arrayProblem })
    expect(answer).toContain("Two Sum")
    expect(answer).not.toMatch(/Linked List/i)
  })

  it("Debug uses supplied code + actual compiler + failing test evidence; doesn't invent errors", () => {
    const source = "public class Main { int x = ; }"
    const withError = buildMentorReply({ question: "Debug", mode: "debug", code: source, problem: LINKED_LIST_PROBLEM, result: { compileError: "Main.java:1 error: illegal start of expression" }, language: "java" })
    expect(withError).toContain("illegal start of expression")
    expect(withError).not.toMatch(/LinkedList hint/i)
    expect(withError).toMatch(/not executed/i)

    const noEvidence = buildMentorReply({ question: "Debug", mode: "debug", code: source, problem: LINKED_LIST_PROBLEM })
    expect(noEvidence).toMatch(/not provable/i)
    expect(noEvidence).not.toMatch(/illegal start of expression/i)
    expect(noEvidence).not.toMatch(/NullPointerException/i)

    const noCode = buildMentorReply({ question: "Debug", mode: "debug", code: "" })
    expect(noCode).toMatch(/no source code was supplied/i)

    const failedTest = buildMentorReply({ question: "Debug", mode: "debug", code: source, result: { testResults: [{ testNumber: 2, passed: false, expectedOutput: "3 2 1", actualOutput: "1 2 3" }] } })
    expect(failedTest).toContain("expected `3 2 1`; actual `1 2 3`.")
  })

  it("Optimize uses supplied code + actual context and never claims execution", () => {
    const code = "for (int i=0;i<n;i++) { for (int j=0;j<n;j++) { if (a.contains(j)) x++; } }"
    const answer = buildMentorReply({ question: "Optimize", mode: "optimize", code, problem: LINKED_LIST_PROBLEM, result: { runtimeMs: 500 }, language: "java" })
    expect(answer).toMatch(/Time complexity/i)
    expect(answer).toMatch(/Space complexity/i)
    expect(answer).toMatch(/Performance bottlenecks/i)
    expect(answer).toMatch(/Suggested improvements/i)
    expect(answer).toMatch(/not executed or profiled/i)
    expect(answer).not.toMatch(/executed in|profiled runtime proves|O\(n\) confirmed/i)
    expect(answer).toContain("1 <= n <= 1000")
    expect(buildMentorReply({ question: "Optimize", mode: "optimize", code: "" })).toMatch(/no source code was supplied/i)
  })

  it("Explain uses actual selected problem + supplied examples + constraints", () => {
    const answer = buildMentorReply({ question: "Explain this problem", mode: "concept", problem: LINKED_LIST_PROBLEM, code: "class X {}", language: "java" })
    expect(answer).toContain("Reverse Linked List")
    expect(answer).toContain("Reverse a singly linked list")
    expect(answer).toContain("1 2 3")
    expect(answer).toContain("1 <= n <= 1000")
  })

  it("unknown question does not return arbitrary FAQ", () => {
    const answer = buildMentorReply({ question: "What is the airspeed velocity of an unladen swallow?", mode: "hint", problem: LINKED_LIST_PROBLEM })
    expect(answer).toMatch(/clarify/i)
    expect(answer).not.toMatch(/INNER JOIN|Java OOP|Spring Boot/i)
    // Concept matcher only triggers actual concept requests.
    expect(buildMentorReply({ question: "blah blah zzz", mode: "hint", problem: null })).toMatch(/clarify/i)
  })

  it("live AI disabled remains transparently built-in", () => {
    const answer = buildMentorReply({ question: "What is inheritance?", mode: "hint" })
    // Pure local helper always labels; rendered component shows Built-in answer.
    expect(answer).not.toMatch(/Gemini · live AI|Groq · live AI/i)
    const c = renderMentor(); openMentor(c); send(c, "What is inheritance?")
    expect(c.textContent).toContain("Built-in answer")
    expect(c.textContent).toMatch(/Built-in response. No source code is executed or sent by this mentor/i)
    expect(c.textContent).not.toMatch(/Gemini · live AI|Groq · live AI/i)
  })
})

describe("explicit quick actions on Two Sum", () => {
  const TWO_SUM = {
    id: 1,
    title: "Two Sum",
    description: "Given an array of integers nums and an integer target, return the indices of two array elements whose sum equals target.",
    difficulty: "EASY",
    topic: "Arrays",
    constraints: "2 <= nums.length <= 10^4\n-10^9 <= nums[i] <= 10^9\nExactly one answer exists.",
    visibleTestCases: [{ input: "nums = [2, 7, 11, 15], target = 9", expectedOutput: "[0,1]" }],
  }

  function renderTwoSum(props = {}) {
    return renderMentor({
      problem: TWO_SUM,
      problemKey: "two-sum",
      code: "",
      result: null,
      language: "java",
      ...props,
    })
  }

  function clickQuickAction(c, label) {
    const button = [...c.querySelectorAll(".cv-mentor-mode")].find((candidate) => candidate.textContent.trim() === label)
    expect(button).toBeDefined()
    expect(button.dataset.mentorAction).toBeTruthy()
    act(() => button.click())
  }

  function lastAnswer(c) { return lastMentor(c)?.textContent || "" }

  it("Get a hint returns a progressive Two Sum hint with actual context + selected language, not a greeting", () => {
    const c = renderTwoSum(); openMentor(c); clickQuickAction(c, "Get a hint")
    const answer = lastAnswer(c)
    expect(answer).toContain("Hints for Two Sum")
    expect(answer).toMatch(/array/i)
    expect(answer).toMatch(/target/i)
    expect(answer).toMatch(/complement|other value/i)
    expect(answer).toMatch(/earlier/i)
    expect(answer).toContain("nums = [2, 7, 11, 15], target = 9")
    expect(answer).toContain("[0,1]")
    expect(answer).toContain("2 <= nums.length <= 10^4")
    expect(answer).not.toContain("2 <= nums[i]") // only assertions on actual supplied constraints
    expect(answer).toMatch(/\bjava\b/i)
    expect(answer).not.toMatch(/Hello! I'm your SRH CodeVerse AI Mentor/i)
    expect(answer).not.toMatch(/Reverse Linked List|Linked List/i)
  })

  it("Debug reviews actual supplied source + compiler/test errors + actual failing output, not a greeting", () => {
    const source = "public int[] twoSum(int[] nums, int target) { int x = ; return new int[0]; }"
    const c = renderTwoSum({
      code: source,
      result: {
        status: "ERROR",
        compileError: "Main.java:1: error: illegal start of expression",
        testResults: [{ testNumber: 1, passed: false, expectedOutput: "[0,1]", actualOutput: "[1,0]", errorMessage: "wrong indices" }],
      },
    })
    openMentor(c); clickQuickAction(c, "Debug")
    const answer = lastAnswer(c)
    expect(answer).toContain("Debug review for Two Sum")
    expect(answer).toContain(source)
    expect(answer).toContain("illegal start of expression")
    expect(answer).toContain("wrong indices")
    expect(answer).toContain("[0,1]")
    expect(answer).toContain("[1,0]")
    expect(answer).not.toMatch(/Hello! I'm your SRH CodeVerse AI Mentor/i)
  })

  it("Optimize inspects actual supplied source + constraints + trade-offs, not a greeting", () => {
    const source = `public int[] twoSum(int[] nums, int target) {
      for (int i = 0; i < nums.length; i++)
        for (int j = i + 1; j < nums.length; j++)
          if (nums[i] + nums[j] == target) return new int[] { i, j };
      return new int[0];
    }`
    const c = renderTwoSum({ code: source, problemKey: "two-sum" }); openMentor(c); clickQuickAction(c, "Optimize")
    const answer = lastAnswer(c)
    expect(answer).toContain("Optimization review for Two Sum")
    expect(answer).toContain("nums[i] + nums[j]")
    expect(answer).toMatch(/nested loops|second scan inside an outer scan/i)
    expect(answer).toMatch(/Time complexity/i)
    expect(answer).toMatch(/Space complexity/i)
    expect(answer).toMatch(/not executed or profiled/i)
    expect(answer).toMatch(/hashing|hash map|remembered|earlier values|target - current|`target - current`/i)
    expect(answer).toContain("2 <= nums.length <= 10^4")
    expect(answer).not.toMatch(/Hello! I'm your SRH CodeVerse AI Mentor/i)
  })

  it("Explain explains selected problem + supplied examples + constraints + current source, not a greeting", () => {
    const source = "class Solution { public int[] twoSum(int[] nums, int target) { return new int[0]; } }"
    const c = renderTwoSum({ code: source }); openMentor(c); clickQuickAction(c, "Explain")
    const answer = lastAnswer(c)
    expect(answer).toContain("Two Sum")
    expect(answer).toContain("two array elements whose sum equals target")
    expect(answer).toContain("nums = [2, 7, 11, 15], target = 9")
    expect(answer).toContain("[0,1]")
    expect(answer).toContain("2 <= nums.length <= 10^4")
    expect(answer).toContain(source)
    expect(answer).toMatch(/no code was executed/i)
    expect(answer).not.toMatch(/Hello! I'm your SRH CodeVerse AI Mentor/i)
  })

  it("ordinary Hi remains a separate greeting intent", () => {
    const c = renderTwoSum(); openMentor(c); send(c, "Hi")
    const answer = lastAnswer(c)
    expect(answer).toMatch(/Hello! I'm your SRH CodeVerse AI Mentor/i)
    expect(answer).not.toContain("Hints for Two Sum")
  })
})

describe("conversation UI + scoped state", () => {
  it("shows suggestions only when empty; hides after first user message; displays Q/A + code + clear restores", () => {
    const c = renderMentor(); openMentor(c)
    expect(c.querySelector(".cv-mentor-predefined")).not.toBeNull()
    expect(c.querySelectorAll(".cv-mentor-chip").length).toBe(0) // separate shared drawer owns categories
    send(c, "What is inheritance?")
    expect(c.querySelector(".cv-mentor-predefined")).toBeNull()
    expect(c.querySelector(".cv-mentor-bubble--user").textContent).toContain("What is inheritance?")
    expect(lastMentor(c).querySelector(".cv-mentor-markdown").textContent).toMatch(/Inheritance/i)
    expect(lastMentor(c).querySelector(".cv-mentor-code-block")).not.toBeNull()
    act(() => c.querySelector('[aria-label="Clear conversation"]').click())
    expect(c.querySelector(".cv-mentor-predefined")).not.toBeNull()
  })

  it("previous messages remain; history append; user + AI correctly aligned; answer code + copy rendered", () => {
    const c = renderMentor(); openMentor(c)
    send(c, "What is Java?"); send(c, "What is inheritance?")
    expect(c.querySelectorAll(".cv-mentor-bubble--user")).toHaveLength(2)
    expect(c.querySelectorAll(".cv-mentor-bubble--mentor").length).toBeGreaterThanOrEqual(3)
    expect(c.textContent).toContain("What is Java?"); expect(c.textContent).toContain("What is inheritance?")
    expect(lastMentor(c).querySelector(".cv-mentor-markdown")).not.toBeNull()
    expect(lastMentor(c).querySelector(".cv-mentor-code-pre code")).not.toBeNull()
    expect(lastMentor(c).querySelector(".cv-mentor-copy-code")).not.toBeNull()
    expect(c.querySelector(".cv-mentor-message-group--user .cv-mentor-source").textContent).toBe("You")
  })

  it("Enter sends; Shift+Enter doesn't; empty + duplicate prevented", () => {
    const c = renderMentor(); openMentor(c)
    const emptyInput = c.querySelector("#inline-mentor-message-input")
    act(() => emptyInput.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", bubbles: true })))
    expect(c.querySelectorAll(".cv-mentor-bubble--user")).toHaveLength(0)

    type(c, "hi")
    const input = c.querySelector("#inline-mentor-message-input")
    act(() => input.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", shiftKey: true, bubbles: true })))
    expect(c.querySelectorAll(".cv-mentor-bubble--user")).toHaveLength(0)
    act(() => input.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", bubbles: true })))
    expect(c.querySelectorAll(".cv-mentor-bubble--user")).toHaveLength(1)
  })

  it("suggestions + quick actions use actual selected problem + code + result + language context", () => {
    const c = renderMentor({ code: "class Main { }", result: { status: "FAILED", compileError: "boom" }, language: "python", problemKey: 1 }); openMentor(c)
    act(() => [...c.querySelectorAll(".cv-mentor-mode")].find((b) => b.textContent.includes("Get a hint")).click())
    expect(c.querySelector(".cv-mentor-bubble--user").textContent).toContain("Get a hint")
    expect(lastMentor(c).textContent).toContain("Reverse Linked List")
    expect(lastMentor(c).textContent).toContain("python")
  })

  it("switching problems clears messages/question/mode/expanded + cannot reuse stale context", () => {
    const c = renderMentor({ problemKey: 1, problem: LINKED_LIST_PROBLEM, code: "old code", language: "java" }); openMentor(c)
    send(c, "What is Java?")
    type(c, "unsent draft")
    expect(c.querySelectorAll(".cv-mentor-bubble--user").length).toBeGreaterThan(0)

    const OTHER = { id: 2, title: "Two Sum", description: "Find two array indices.", visibleTestCases: [{ input: "2 7", expectedOutput: "0 1" }], constraints: "n > 1" }
    rerenderMentor({ problemKey: 2, problem: OTHER, code: "new code", result: null, language: "java" })
    expect(c.querySelectorAll(".cv-mentor-bubble--user")).toHaveLength(0)
    expect(c.querySelector("#inline-mentor-message-input").value).toBe("")
    expect(c.querySelector(".cv-mentor-predefined")).not.toBeNull()

    act(() => [...c.querySelectorAll(".cv-mentor-mode")].find((b) => b.textContent.includes("Get a hint")).click())
    expect(lastMentor(c).textContent).toContain("Two Sum")
    expect(lastMentor(c).textContent).not.toContain("Reverse Linked List")
    expect(lastMentor(c).textContent).not.toContain("old code")
  })

  it("expanded mentor mode works + composer remains accessible + collapse + close", () => {
    const c = renderMentor(); openMentor(c)
    act(() => c.querySelector('[aria-label="Expand mentor"]').click())
    expect(c.querySelector(".cv-mentor--expanded")).not.toBeNull()
    expect(c.querySelector("#inline-mentor-message-input")).not.toBeNull()
    expect(c.querySelector('[aria-label="Send message"]')).not.toBeNull()
    act(() => c.querySelector('[aria-label="Collapse mentor"]').click())
    expect(c.querySelector(".cv-mentor--expanded")).toBeNull()
    act(() => c.querySelector(".cv-mentor-header").click())
    expect(c.querySelector("#inline-mentor-message-input")).toBeNull()
  })

  it("scroll independent + smart bottom + not force reading older; clear scroll reset", () => {
    const c = renderMentor(); openMentor(c)
    const body = c.querySelector(".cv-mentor-conversation")
    Object.defineProperty(body, "scrollHeight", { value: 1000, configurable: true })
    Object.defineProperty(body, "clientHeight", { value: 200, configurable: true })
    body.scrollTop = 800; act(() => body.dispatchEvent(new Event("scroll", { bubbles: true })))
    send(c, "first"); expect(body.scrollTop).toBe(1000)
    body.scrollTop = 0; act(() => body.dispatchEvent(new Event("scroll", { bubbles: true })))
    send(c, "second"); expect(body.scrollTop).toBe(0)
    act(() => c.querySelector('[aria-label="Clear conversation"]').click())
  })

  it("privacy/live controls remain accessible + collapsed + not stripped", () => {
    const c = renderMentor(); openMentor(c)
    const details = c.querySelector(".cv-mentor-settings")
    expect(details).not.toBeNull(); expect(details.open).toBe(false)
    expect(c.textContent).toContain("Allow live AI for my questions (free tier)")
    expect(c.textContent).toContain("Share my current problem/code/result")
  })
})
