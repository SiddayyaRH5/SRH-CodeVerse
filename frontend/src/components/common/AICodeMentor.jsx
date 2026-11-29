import { useCallback, useMemo, useRef, useState } from "react"
import { ChevronDown, Send } from "lucide-react"
import { analyzeCode } from "../../utils/mentorGuidance"
import MentorIdentity from "./MentorIdentity"

const MODES = [
  ["hint", "Get a hint"],
  ["debug", "Debug"],
  ["optimize", "Optimize"],
  ["concept", "Explain"],
]

const GREETING = {
  id: "inline-mentor-greeting",
  role: "mentor",
  text: "Ask about your current problem, code or last submission. Guidance is generated locally from your work.",
}

/**
 * Compact inline mentor for the coding workspace. It uses the same single
 * conversation list as the global drawer, so guidance is never rendered twice.
 */
export default function AICodeMentor({ code, problem, result }) {
  const [open, setOpen] = useState(false)
  const [mode, setMode] = useState("hint")
  const [question, setQuestion] = useState("")
  const [messages, setMessages] = useState([GREETING])
  const idRef = useRef(0)
  const inFlightRef = useRef(false)
  const bodyRef = useRef(null)

  const analysis = useMemo(
    () => analyzeCode(code, problem, result),
    [code, problem, result]
  )

  const buildReply = useCallback((selectedMode) => {
    if (selectedMode === "debug") {
      return result?.compileError
        ? `Start with the compiler error. ${result.compileError}`
        : result?.status === "FAILED"
          ? "Start with the first failing test. Compare its expected output with your actual output; change one thing at a time."
          : "Run a focused edge-case check: empty input, duplicates, maximum values, and a case where the answer is obvious."
    }
    if (selectedMode === "optimize") {
      return `Correctness first, then optimize. ${analysis.tips.join(" ")}`
    }
    if (selectedMode === "concept") {
      return analysis.body
    }
    return `${analysis.title}. ${analysis.body} ${analysis.tips.join(" ")}`.trim()
  }, [analysis, result])

  const submitQuestion = () => {
    const text = question.trim()
    if (!text || inFlightRef.current) return
    inFlightRef.current = true
    setQuestion("")
    const userMessage = { id: `inline-user-${++idRef.current}`, role: "user", text }
    const mentorMessage = { id: `inline-reply-${++idRef.current}`, role: "mentor", text: buildReply(mode) }
    setMessages((current) => [...current.slice(-8), userMessage, mentorMessage])
    inFlightRef.current = false
    if (bodyRef.current) bodyRef.current.scrollTop = bodyRef.current.scrollHeight
  }

  return (
    <section className="cv-mentor mt-5">
      <button
        type="button"
        className="cv-mentor-header"
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
      >
        <span className="flex items-center gap-3 text-left">
          <span className="cv-mentor-icon"><MentorIdentity size={24} /></span>
          <span>
            <span className="block text-sm font-bold">AI Code Mentor</span>
            <span className="block text-[11px] text-[var(--cv-muted)]">Local hints, debugging and optimization guidance</span>
          </span>
        </span>
        <ChevronDown
          size={18}
          strokeWidth={2}
          aria-hidden="true"
          className={`text-violet-500 transition-transform${open ? " rotate-180" : ""}`}
        />
      </button>

      {open && (
        <div className="cv-mentor-panel">
          <div className="mb-3 flex flex-wrap gap-2">
            {MODES.map(([value, label]) => (
              <button
                key={value}
                type="button"
                aria-pressed={mode === value}
                onClick={() => setMode(value)}
                className="cv-mentor-mode"
              >
                {label}
              </button>
            ))}
          </div>

          <div
            ref={bodyRef}
            className="cv-mentor-message cv-mentor-scroll cv-mentor-thread"
            role="log"
            aria-live="polite"
            aria-label="Mentor conversation"
          >
            {messages.map((message) => (
              <div
                key={message.id}
                className={`cv-mentor-bubble cv-mentor-bubble--${message.role}`}
              >
                {message.text}
              </div>
            ))}
          </div>

          <div className="mt-3 flex gap-2">
            <input
              value={question}
              onChange={(event) => setQuestion(event.target.value)}
              onKeyDown={(event) => event.key === "Enter" && submitQuestion()}
              className="cv-input !min-h-[42px] !py-2 !text-xs"
              placeholder="Ask a question about your approach..."
              aria-label="Ask the mentor a question"
            />
            <button
              type="button"
              onClick={submitQuestion}
              disabled={!question.trim()}
              aria-label="Ask the mentor"
              className="cv-toolbar-button cv-toolbar-button--primary inline-flex items-center gap-1.5 disabled:opacity-50"
            >
              <Send size={14} strokeWidth={2} aria-hidden="true" />
              Ask
            </button>
          </div>

          <p className="cv-mentor-notice">
            Local guidance only. No AI service is connected and your code is never executed or submitted by the mentor.
          </p>
        </div>
      )}
    </section>
  )
}
