/**
 * @vitest-environment jsdom
 */
import { act } from "react"
import { createRoot } from "react-dom/client"
import { MemoryRouter } from "react-router-dom"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"
import ProblemDetail from "./ProblemDetail"
import { getImportedProblemData, getMyLastCode, getProblemDetail } from "../../api/problemApi"

let currentId="1"
let sharedContexts=[]

vi.mock("react-router-dom", async () => { const actual=await vi.importActual("react-router-dom"); return {...actual,useParams:()=>({id:currentId})} })
vi.mock("../../api/problemApi",()=>({getProblemDetail:vi.fn(),getHint:vi.fn(),runCode:vi.fn(),submitCode:vi.fn(),getMyLastCode:vi.fn(),getImportedProblemData:vi.fn()}))
vi.mock("../../components/editor/CodeEditor",()=>({default:()=> <div data-testid="editor" />}))
vi.mock("canvas-confetti",()=>({default:vi.fn()}))
vi.mock("../../components/common/ProtectedContent",()=>({default:({children})=> <>{children}</>}))
vi.mock("../../components/common/DifficultyBadge",()=>({default:()=> <span />}))
vi.mock("../../components/common/AICodeMentor",()=>({default:(props)=> { sharedContexts.push(props); return <div data-testid="mentor" /> }}))
vi.mock("../../context/useMentorContext",()=>({useMentorContext:()=>({setContext:vi.fn()})}))
vi.mock("../../context/AuthContext",()=>({useAuth:()=>({user:{username:"demo"}})}))
vi.mock("../../utils/srhStudy",()=>({isBookmarked:()=>false,toggleBookmark:()=>false,getNote:()=>"",saveNote:()=>{}}))

function problem(id,title){ return {id:Number(id),title,description:`Description for ${title}`,difficulty:"EASY",topic:"Test",estimatedTimeMinutes:5,visibleTestCases:[],starterCode:`code-${id}`,constraints:""} }
function deferred(){ let resolve; const promise=new Promise(r=>{resolve=r}); return {promise,resolve} }

let container,root
function render(){ container=document.createElement("div");document.body.appendChild(container);root=createRoot(container); act(()=>root.render(<MemoryRouter><ProblemDetail /></MemoryRouter>)) }
function rerender(){ act(()=>root.render(<MemoryRouter><ProblemDetail /></MemoryRouter>)) }
async function settle(){ await act(async()=>{await Promise.resolve();await Promise.resolve();await Promise.resolve()}) }

beforeEach(()=>{ currentId="1";sharedContexts=[]; getMyLastCode.mockImplementation(async(id)=>({data:{code:`saved-${id}`}}));getImportedProblemData.mockResolvedValue({data:{}}) })
afterEach(()=>{act(()=>root?.unmount());container?.remove();vi.clearAllMocks()})

describe("Practice problem scope",()=>{
  it("navigating problems resets stale rendered problem + mentor scope + out-of-order responses",async()=>{
    const first=deferred(); const second=deferred()
    getProblemDetail.mockImplementation((id)=> id==="1" ? first.promise : second.promise)
    render(); sharedContexts=[]; currentId="1"
    // render above used id1; switch to id2 before old request resolves
    currentId="2"; rerender(); sharedContexts=[]
    first.resolve({data:problem(1,"Old Linked List")}); await settle()
    expect(container.textContent).not.toContain("Old Linked List")
    expect(sharedContexts.some(p=>p.problem?.title==="Old Linked List")).toBe(false)

    second.resolve({data:problem(2,"Two Sum")}); await settle()
    const latest=sharedContexts.at(-1)
    expect(latest.problemKey).toBe("2"); expect(latest.problem.title).toBe("Two Sum"); expect(latest.problem.description).toContain("Two Sum")
    expect(latest.code).toBe("saved-2"); expect(latest.result).toBe(null); expect(latest.problem.title).not.toContain("Old Linked List")
  })
})
