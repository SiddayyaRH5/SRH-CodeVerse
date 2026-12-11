/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"
import AIMentorDrawer from "./AIMentorDrawer"
import { AuthProvider } from "../../context/AuthContext"
import { MentorProvider } from "../../context/MentorContext"
import { useMentorContext } from "../../context/useMentorContext"
import { askHybridMentor, getMentorStatus, getMentorTopics } from "../../api/mentorApi"

vi.mock("../../api/mentorApi", () => ({ askHybridMentor: vi.fn(), getMentorStatus: vi.fn(), getMentorTopics: vi.fn() }))

let setSharedContext
function ContextInjector() { setSharedContext = useMentorContext().setContext; return null }

let container, root
function render() {
  container = document.createElement("div"); document.body.appendChild(container); root = createRoot(container)
  act(() => root.render(<MemoryRouter><AuthProvider><MentorProvider><ContextInjector /><AIMentorDrawer /></MentorProvider></AuthProvider></MemoryRouter>))
}
function open() { act(() => container.querySelector('[aria-label="Open AI Code Mentor"]').click()) }
function type(text) { const i=container.querySelector("#mentor-message-input"); const set=Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,"value").set; act(()=>{set.call(i,text);i.dispatchEvent(new Event("input",{bubbles:true}))}) }
function send(text) { type(text); act(()=>container.querySelector('[aria-label="Send message"]').click()) }
function answer(text) { return { data:{ answer:text, source:"faq", label:"Built-in answer", suggestions:[] } } }

beforeEach(() => {
  localStorage.setItem("srhcodeverse_token","mock"); localStorage.setItem("srhcodeverse_username","demo"); localStorage.setItem("srhcodeverse_role","STUDENT")
  getMentorStatus.mockResolvedValue({data:{}}); getMentorTopics.mockResolvedValue({data:{categories:["Java"],suggestions:[]}}); askHybridMentor.mockResolvedValue(answer("old answer"))
})
afterEach(()=>{act(()=>root?.unmount());container?.remove();vi.clearAllMocks()})

describe("problem-scoped conversation", () => {
  it("switching problem clears history + sends only current problem context", async () => {
    render(); open()
    act(()=>setSharedContext({problemKey:"1",problem:{id:1,title:"Reverse Linked List",description:"Reverse links",constraints:"n <= 5",visibleTestCases:[{input:"1",expectedOutput:"1"}]},code:"old code",result:{status:"FAILED"},language:"java"}))
    const checks=container.querySelectorAll(".cv-mentor-check input")
    act(()=>{ if(!checks[0].checked) checks[0].click(); if(!checks[1].checked) checks[1].click(); })
    send("What is inheritance?"); await act(async()=>{await Promise.resolve();await Promise.resolve();await Promise.resolve()})
    expect(container.textContent).toContain("old answer")

    act(()=>setSharedContext({problemKey:"2",problem:{id:2,title:"Two Sum",description:"Find two indices",constraints:"n > 1",visibleTestCases:[{input:"2",expectedOutput:"1"}]},code:"new code",result:null,language:"python"}))
    await act(async()=>{await Promise.resolve()})
    expect(container.textContent).not.toContain("old answer"); expect(container.querySelectorAll(".cv-mentor-bubble--user")).toHaveLength(0); expect(container.querySelector(".cv-mentor-suggestions")).not.toBeNull()

    askHybridMentor.mockResolvedValueOnce(answer("new answer"))
    send("Get a hint"); await act(async()=>{await Promise.resolve();await Promise.resolve();await Promise.resolve()})
    const payload=askHybridMentor.mock.calls.at(-1)[0]
    expect(payload.context.problemTitle).toBe("Two Sum")
    expect(payload.context.problemStatement).toContain("Find two indices"); expect(payload.context.problemStatement).not.toContain("Reverse Linked List"); expect(payload.context.problemStatement).toContain("n > 1")
    expect(payload.context.sourceCode).toBe("new code"); expect(payload.context.programmingLanguage).toBe("python"); expect(payload.context.sourceCode).not.toContain("old code")
    expect(payload.history).toEqual([]) // old problem's Q/A can't leak
    expect(container.textContent).not.toContain("old answer")
  })

  it("out-of-order old-problem response cannot append after switching + clear restores suggestions while pending", async () => {
    let resolveOld
    askHybridMentor.mockReturnValue(new Promise(resolve=>{resolveOld=resolve}))
    render(); open()
    act(()=>setSharedContext({problemKey:"1",problem:{id:1,title:"Old"},code:"old"}))
    send("old question")
    act(()=>setSharedContext({problemKey:"2",problem:{id:2,title:"New"},code:"new"}))
    await act(async()=>{await Promise.resolve()})
    await act(async()=>{resolveOld(answer("STALE OLD ANSWER"));await Promise.resolve()})
    expect(container.textContent).not.toContain("STALE OLD ANSWER")

    // Clear while a new request is pending; old completion can't append.
    let resolvePending
    askHybridMentor.mockReturnValue(new Promise(resolve=>{resolvePending=resolve}))
    send("new question")
    act(()=>container.querySelector('[aria-label="Clear conversation"]').click())
    expect(container.querySelector(".cv-mentor-suggestions")).not.toBeNull(); expect(container.querySelector(".cv-mentor-pending")).toBeNull()
    await act(async()=>{resolvePending(answer("LATE ANSWER"));await Promise.resolve()})
    expect(container.textContent).not.toContain("LATE ANSWER")
  })
})
