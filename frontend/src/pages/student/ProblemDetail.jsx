import { useState, useEffect, useRef } from "react"
import { useParams } from "react-router-dom"
import CodeEditor from "../../components/editor/CodeEditor"
import { getProblemDetail, getHint, runCode, submitCode, getMyLastCode, getImportedProblemData } from "../../api/problemApi"
import DifficultyBadge from "../../components/common/DifficultyBadge"
import ProtectedContent from "../../components/common/ProtectedContent"
import { invalidate } from "../../utils/cache"
import { useAuth } from "../../context/AuthContext"
import { isBookmarked, toggleBookmark, getNote, saveNote } from "../../utils/srhStudy"
import { safeGetItem, safeSetItem } from "../../utils/storage"
import AICodeMentor from "../../components/common/AICodeMentor"
import { useMentorContext } from "../../context/useMentorContext"
import { ChevronDown } from "lucide-react"

const LANGUAGE_STARTERS = {
  java: "",
  python: `import sys

def main():
    data = sys.stdin.read().strip()
    # Write your solution here
    print(data)

if __name__ == "__main__":
    main()
`,
  javascript: `const fs = require("fs");

const input = fs.readFileSync(0, "utf8").trim();

// Write your solution here
console.log(input);
`,
}

function getLanguageStarter(language, problem, importedStarterCodes = {}) {
  const imported = importedStarterCodes?.[language]
  if (imported) return imported
  if (language === "java") return problem?.starterCode || ""
  return LANGUAGE_STARTERS[language] || ""
}

function fireConfetti() {
  import("canvas-confetti")
    .then(({ default: confetti }) => {
      confetti({
        particleCount: 120,
        spread: 80,
        origin: { y: 0.6 },
        colors: ["#f97316", "#ea580c", "#4ade80", "#ffffff"],
      })
    })
    .catch(() => {})
}

function ProblemDetail() {
  const { id } = useParams()
  const { user } = useAuth()
  const [problem, setProblem] = useState(null)
  const [code, setCode] = useState("")
  const [language, setLanguage] = useState("java")
  const [languageCodes, setLanguageCodes] = useState({})
  const [importedStarterCodes, setImportedStarterCodes] = useState({})
  const [importedExamples, setImportedExamples] = useState([])
  const [evaluationInfo, setEvaluationInfo] = useState(null)
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(true)
  const [revealedHints, setRevealedHints] = useState([])
  const [hintError, setHintError] = useState("")
  const [showPasteWarning, setShowPasteWarning] = useState(false)
  const [running, setRunning] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [result, setResult] = useState(null)
  const [editorTheme, setEditorTheme] = useState(() => safeGetItem("srhcodeverse_editor_theme") || "vs-dark")
  const [mobileTab, setMobileTab] = useState("description") // "description" | "editor"
  const [bookmarked, setBookmarked] = useState(false)
  const [noteOpen, setNoteOpen] = useState(false)
  const [note, setNote] = useState("")
  const { setContext: setMentorContext } = useMentorContext()
  const currentProblemIdRef = useRef(id)
  currentProblemIdRef.current = id

  useEffect(() => {
    setMentorContext({ problem, code, result, problemKey: id, language })
  }, [problem, code, result, id, language, setMentorContext])

  useEffect(() => {
    let cancelled = false

    // Never render or share another problem's stale title/code/result/history.
    setLoading(true)
    setError("")
    setProblem(null)
    setCode("")
    setResult(null)
    setRunning(false)
    setSubmitting(false)
    setRevealedHints([])
    setHintError("")
    setLanguageCodes({})
    setImportedStarterCodes({})
    setImportedExamples([])
    setEvaluationInfo(null)

    Promise.all([
      getProblemDetail(id),
      getMyLastCode(id).catch(() => ({ data: {} })),
      getImportedProblemData(id).catch(() => ({ data: {} })),
    ])
      .then(([problemRes, codeRes, importedRes]) => {
        if (cancelled) return
        setProblem(problemRes.data)
        const imported = importedRes.data || {}
        const starters = imported.starterCodes || {}
        setImportedStarterCodes(starters)
        setImportedExamples(imported.examples || [])
        setEvaluationInfo(imported.evaluation || null)
        setBookmarked(isBookmarked(id))
        setNote(getNote(id))
        const initialCode = codeRes.data.code || starters.java || problemRes.data.starterCode || ""
        setCode(initialCode)
        setLanguageCodes({ java: initialCode })
      })
      .catch((err) => { if (!cancelled) setError(err.response?.data?.message || "Failed to load problem") })
      .finally(() => { if (!cancelled) setLoading(false) })

    return () => { cancelled = true }
  }, [id])

  const handleRevealHint = async (hintNumber) => {
    const requestProblemId = id
    setHintError("")
    try {
      const res = await getHint(requestProblemId, hintNumber)
      if (requestProblemId !== currentProblemIdRef.current) return
      setRevealedHints((prev) => [...prev, res.data])
    } catch (err) {
      if (requestProblemId !== currentProblemIdRef.current) return
      setHintError(err.response?.data?.message || "Hint not available")
    }
  }

  const handleThemeChange = (theme) => {
    setEditorTheme(theme)
    safeSetItem("srhcodeverse_editor_theme", theme)
  }

  const handleLanguageChange = (nextLanguage) => {
    if (nextLanguage === language) return

    setLanguageCodes((prev) => ({
      ...prev,
      [language]: code,
    }))

    setLanguage(nextLanguage)
    setCode(
      languageCodes[nextLanguage] ??
      getLanguageStarter(nextLanguage, problem, importedStarterCodes)
    )
    setResult(null)
  }

  const handleReset = () => {
    if (!window.confirm("Reset this language to its starter code? Your current changes will be lost.")) return

    const starter = getLanguageStarter(language, problem, importedStarterCodes)
    setCode(starter)
    setLanguageCodes((prev) => ({
      ...prev,
      [language]: starter,
    }))
    setResult(null)
  }

  const handleRun = async () => {
    const requestProblemId = id
    const requestCode = code
    const requestLanguage = language
    setRunning(true)
    setResult(null)
    try {
      const res = await runCode(requestProblemId, requestCode, requestLanguage)
      if (requestProblemId !== currentProblemIdRef.current) return
      setResult(res.data)
    } catch (err) {
      if (requestProblemId !== currentProblemIdRef.current) return
      setResult({ status: "ERROR", compileError: err.response?.data?.message || "Failed to run code" })
    } finally {
      if (requestProblemId === currentProblemIdRef.current) setRunning(false)
    }
  }

  const handleSubmit = async () => {
    const requestProblemId = id
    const requestCode = code
    const requestLanguage = language
    setSubmitting(true)
    setResult(null)
    try {
      const res = await submitCode(requestProblemId, requestCode, requestLanguage)
      if (requestProblemId !== currentProblemIdRef.current) return
      setResult(res.data)
      if (res.data.status === "PASSED") {
        fireConfetti()
        invalidate(`problems:${user?.username}`)
      }
    } catch (err) {
      if (requestProblemId !== currentProblemIdRef.current) return
      setResult({ status: "ERROR", compileError: err.response?.data?.message || "Failed to submit code" })
    } finally {
      if (requestProblemId === currentProblemIdRef.current) setSubmitting(false)
    }
  }

  if (loading) return <p className="text-[var(--color-text-secondary)]">Loading problem...</p>
  if (error) return <p className="text-[var(--color-danger)]">{error}</p>

  const nextHintNumber = revealedHints.length + 1

  return (
    <div className="cv-premium-page cv-practice-page">
      {/* Mobile tab switcher - hidden on lg+ */}
      <div className="cv-mobile-tabs flex lg:hidden gap-2 mb-3">
        <button type="button"
          onClick={() => setMobileTab("description")}
          className={`flex-1 text-sm py-2 rounded ${
            mobileTab === "description"
              ? "bg-[var(--color-forge-500)] text-white"
              : "bg-[var(--color-bg-secondary)] text-[var(--color-text-secondary)] border border-[var(--color-border)]"
          }`}
        >
          Description
        </button>
        <button type="button"
          onClick={() => setMobileTab("editor")}
          className={`flex-1 text-sm py-2 rounded ${
            mobileTab === "editor"
              ? "bg-[var(--color-forge-500)] text-white"
              : "bg-[var(--color-bg-secondary)] text-[var(--color-text-secondary)] border border-[var(--color-border)]"
          }`}
        >
          Editor
        </button>
      </div>

      <div className="cv-practice-workspace">
        {/* Left: description panel */}
        <div
          className={`cv-practice-description cv-workspace-description ${mobileTab === "description" ? "block" : "hidden"} lg:block`}
        >
          <ProtectedContent>
            <div className="flex items-center gap-3 mb-3 flex-wrap">
              <h1 className="text-lg sm:text-xl font-bold">{problem.title}</h1>
              <DifficultyBadge difficulty={problem.difficulty} />
              <button
                type="button"
                onClick={() => { const next = toggleBookmark(problem); setBookmarked(next) }}
                className="cv-practice-favorite text-lg"
                title={bookmarked ? "Remove bookmark" : "Save problem"}
                aria-label={bookmarked ? "Remove bookmark" : "Save problem"}
                aria-pressed={bookmarked}
              >{bookmarked ? "★" : "☆"}</button>
              <button
                type="button"
                onClick={() => setNoteOpen((v) => !v)}
                className="cv-practice-notes text-sm px-2 py-1 rounded bg-[var(--color-bg-tertiary)] border border-[var(--color-border)]"
                aria-label="Toggle problem notes"
                aria-expanded={noteOpen}
              >📝 Notes</button>
            </div>
            <p className="text-sm text-[var(--color-text-secondary)] mb-4">
              {problem.topic} . {problem.estimatedTimeMinutes} min
            </p>

            <p className="whitespace-pre-wrap text-sm mb-4">{problem.description}</p>

            {noteOpen && (
              <div className="mb-5 p-3 rounded-lg bg-[var(--color-bg-tertiary)] border border-[var(--color-border)]">
                <p className="text-sm font-semibold mb-2">Your private study note</p>
                <textarea value={note} onChange={(e) => setNote(e.target.value)} rows={4}
                  placeholder="Record your approach, edge cases, or what you learned..."
                  className="w-full bg-[var(--color-bg-secondary)] border border-[var(--color-border)] rounded p-2 text-sm focus:outline-none focus:border-[var(--color-forge-500)]" />
                <button type="button" onClick={() => { saveNote(id, note); setNoteOpen(false) }}
                  className="mt-2 text-sm bg-[var(--color-forge-500)] text-white px-3 py-1.5 rounded">
                  Save Note
                </button>
              </div>
            )}

            <AICodeMentor
              code={code}
              problem={problem}
              result={result}
              language={language}
              problemKey={id}
            />

            {problem.constraints && (
              <>
                <h3 className="font-semibold text-sm mb-1">Constraints</h3>
                <p className="whitespace-pre-wrap text-sm text-[var(--color-text-secondary)] mb-4">
                  {problem.constraints}
                </p>
              </>
            )}

            <h3 className="font-semibold text-sm mb-2">Examples</h3>
            {problem.visibleTestCases.map((tc, i) => (
              <div key={i} className="mb-3 text-sm">
                <p className="text-[var(--color-text-secondary)]">Input:</p>
                <pre className="bg-[var(--color-bg-tertiary)] rounded p-2 mb-1 overflow-x-auto">{tc.input}</pre>
                <p className="text-[var(--color-text-secondary)]">Output:</p>
                <pre className="bg-[var(--color-bg-tertiary)] rounded p-2 overflow-x-auto">{tc.expectedOutput}</pre>
              </div>
            ))}

            {/* Hints section */}
            <div className="mt-6 border-t border-[var(--color-border)] pt-4">
              <h3 className="font-semibold text-sm mb-2">Forge Hints 🔥</h3>
              {revealedHints.map((h) => (
                <div key={h.hintNumber} className="mb-2 text-sm p-2 rounded bg-[var(--color-bg-tertiary)]">
                  <span className="text-[var(--color-forge-500)] font-medium">Hint {h.hintNumber}: </span>
                  {h.hint}
                </div>
              ))}
              {hintError && <p className="text-sm text-[var(--color-danger)] mb-2">{hintError}</p>}
              {nextHintNumber <= 3 && (
                <button type="button"
                  onClick={() => handleRevealHint(nextHintNumber)}
                  className="text-sm text-[var(--color-forge-500)] hover:underline"
                >
                  Reveal Hint {nextHintNumber}
                </button>
              )}
            </div>
          </ProtectedContent>
        </div>

        {/* Right: editor panel */}
        <div
          className={`cv-practice-editor cv-editor-shell ${mobileTab === "editor" ? "flex" : "hidden"} lg:flex flex-col overflow-hidden`}
        >
          <div className="cv-editor-toolbar flex items-center justify-between gap-2 flex-wrap border-b border-[var(--color-border)]">
            <div className="flex items-center gap-2 sm:gap-3">
              <span className="cv-select-native">
                <select
                  value={language}
                  onChange={(e) => handleLanguageChange(e.target.value)}
                  disabled={running || submitting}
                  aria-label="Programming language"
                >
                  <option value="java">Java 21</option>
                  <option value="python">Python 3.12</option>
                  <option value="javascript">JavaScript (Node.js 22)</option>
                </select>
                <ChevronDown size={14} strokeWidth={2} aria-hidden="true" />
              </span>
              <span className="cv-select-native">
                <select
                  value={editorTheme}
                  onChange={(e) => handleThemeChange(e.target.value)}
                  aria-label="Editor theme"
                >
                  <option value="vs-dark">Dark</option>
                  <option value="vs">Light</option>
                  <option value="hc-black">High Contrast</option>
                </select>
                <ChevronDown size={14} strokeWidth={2} aria-hidden="true" />
              </span>
            </div>
            <div className="flex gap-2">
              <button type="button"
                onClick={handleReset}
                disabled={running || submitting}
                className="cv-toolbar-button"
                title="Reset to starter code"
                aria-label="Reset to starter code"
              >
                Reset
              </button>
              <button type="button"
                onClick={handleRun}
                disabled={running || submitting}
                className="cv-toolbar-button"
                aria-label={running ? "Running code" : "Run code"}
              >
                {running ? "Running..." : "Run"}
              </button>
              <button type="button"
                onClick={handleSubmit}
                disabled={running || submitting}
                className="cv-toolbar-button cv-toolbar-button--primary"
                aria-label={submitting ? "Submitting solution" : "Submit solution"}
              >
                {submitting ? "Submitting..." : "Submit"}
              </button>
            </div>
          </div>

          {showPasteWarning && (
            <div className="cv-practice-paste-warning">
              Pasting is disabled in Koding Tree. Write every line yourself. Keep forging. 🔥
            </div>
          )}

          <div className="flex-1 min-h-0">
            <CodeEditor
              height="100%"
              language={language}
              theme={editorTheme}
              value={code}
              onChange={(value) => {
                const nextCode = value ?? ""
                setCode(nextCode)
                setLanguageCodes((prev) => ({
                  ...prev,
                  [language]: nextCode,
                }))
              }}
              onMount={(editor, monaco) => {
                editor.onDidPaste(() => {
                  editor.trigger("source", "undo")
                  setShowPasteWarning(true)
                  setTimeout(() => setShowPasteWarning(false), 3000)
                })

                monaco.languages.registerCompletionItemProvider("java", {
                  provideCompletionItems: (model, position) => {
                    const word = model.getWordUntilPosition(position)
                    const range = {
                      startLineNumber: position.lineNumber,
                      endLineNumber: position.lineNumber,
                      startColumn: word.startColumn,
                      endColumn: word.endColumn,
                    }
                    const snippets = [
                      { label: "sout", insertText: "System.out.println($1);", detail: "Print line" },
                      { label: "for", insertText: "for (int ${1:i} = 0; ${1:i} < ${2:n}; ${1:i}++) {\n\t$0\n}", detail: "For loop" },
                      { label: "forEach", insertText: "for (${1:int} ${2:item} : ${3:collection}) {\n\t$0\n}", detail: "For-each loop" },
                      { label: "while", insertText: "while (${1:condition}) {\n\t$0\n}", detail: "While loop" },
                      { label: "if", insertText: "if (${1:condition}) {\n\t$0\n}", detail: "If statement" },
                      { label: "ifelse", insertText: "if (${1:condition}) {\n\t$2\n} else {\n\t$0\n}", detail: "If-else statement" },
                      { label: "main", insertText: "public static void main(String[] args) {\n\t$0\n}", detail: "Main method" },
                      { label: "scanner", insertText: "Scanner sc = new Scanner(System.in);", detail: "Create Scanner" },
                      { label: "arraylist", insertText: "ArrayList<${1:Integer}> ${2:list} = new ArrayList<>();", detail: "ArrayList declaration" },
                      { label: "hashmap", insertText: "HashMap<${1:String}, ${2:Integer}> ${3:map} = new HashMap<>();", detail: "HashMap declaration" },
                      { label: "trycatch", insertText: "try {\n\t$1\n} catch (${2:Exception} e) {\n\t$0\n}", detail: "Try-catch block" },
                    ]
                    return {
                      suggestions: snippets.map((s) => ({
                        label: s.label,
                        kind: monaco.languages.CompletionItemKind.Snippet,
                        insertText: s.insertText,
                        insertTextRules: monaco.languages.CompletionItemInsertTextRule.InsertAsSnippet,
                        detail: s.detail,
                        range,
                      })),
                    }
                  },
                })
              }}
              options={{
                fontSize: Number(safeGetItem("srhcodeverse_editor_fontsize")) || 14,
                minimap: { enabled: false },
                dropIntoEditor: { enabled: false },
                contextmenu: false,
                automaticLayout: true,
              }}
            />
          </div>

          {result && (
            <div className="cv-practice-output">
              {result.compileError ? (
                <div>
                  <p className="text-[var(--color-danger)] font-semibold mb-2 text-sm">⚠ Compile Error</p>
                  <pre className="cv-terminal text-sm text-[var(--color-danger)] whitespace-pre-wrap">{result.compileError}</pre>
                </div>
              ) : (
                <>
                  <p
                    className={`font-semibold mb-2 text-sm ${
                      result.status === "PASSED" ? "text-[var(--color-success)]" : "text-[var(--color-danger)]"
                    }`}
                  >
                    {result.status === "PASSED" ? "🔥 Solution Forged Successfully" : "⚠ Still Forging..."}
                  </p>
                  <p className="text-sm sm:text-sm text-[var(--color-text-secondary)] mb-3">
                    {result.passedTestCount}/{result.totalTestCount} test cases passed . {result.runtimeMs}ms
                  </p>
                  {result.testResults?.map((tr) => (
                    <div key={tr.testNumber} className="mb-2 text-sm sm:text-sm p-2 rounded bg-[var(--color-bg-tertiary)]">
                      <span className={tr.passed ? "text-[var(--color-success)]" : "text-[var(--color-danger)]"}>
                        {tr.passed ? "✓" : "✗"} Test {tr.testNumber} {tr.hidden ? "🔒" : ""}
                      </span>
                      {!tr.hidden && !tr.passed && (
                        <div className="mt-1 text-sm text-[var(--color-text-secondary)]">
                          <p>Expected: {tr.expectedOutput}</p>
                          <p>Got: {tr.actualOutput || "(no output)"}</p>
                          {tr.errorMessage && <p className="text-[var(--color-danger)]">{tr.errorMessage}</p>}
                        </div>
                      )}
                    </div>
                  ))}
                </>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  )
}

export default ProblemDetail
