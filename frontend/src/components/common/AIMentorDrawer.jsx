import { useCallback, useEffect, useRef, useState } from "react"
import { CircleAlert, RotateCcw, Send, X } from "lucide-react"
import { useAuth } from "../../context/AuthContext"
import { useMentorContext } from "../../context/useMentorContext"
import { analyzeCode } from "../../utils/mentorGuidance"
import MentorIdentity from "./MentorIdentity"

const QUICK_ACTIONS = [
  ["Explain problem", "concept"],
  ["Give me a hint", "hint"],
  ["Debug my code", "debug"],
  ["Time complexity", "optimize"],
]

const GREETING = {
  id: "mentor-greeting",
  role: "mentor",
  text: "Ask about your current problem, code or last submission. Guidance is generated locally from your work.",
}

/**
 * Global mentor entry point. No AI service is connected: every reply comes
 * from local heuristics using the current problem, code and result.
 */
export default function AIMentorDrawer() {
  const { user } = useAuth()
  const { context } = useMentorContext()
  const [open, setOpen] = useState(false)
  const [input, setInput] = useState("")
  const [messages, setMessages] = useState([GREETING])
  const [pending, setPending] = useState(false)
  const [error, setError] = useState("")
  const [lastQuestion, setLastQuestion] = useState("")
  const idRef = useRef(0)
  const inFlightRef = useRef(false)
  const inputRef = useRef(null)
  const triggerRef = useRef(null)
  const bodyRef = useRef(null)

  useEffect(() => {
    if (!open) return undefined
    const onKeyDown = (event) => {
      if (event.key === "Escape") {
        setOpen(false)
        triggerRef.current?.focus()
      }
    }
    document.addEventListener("keydown", onKeyDown)
    inputRef.current?.focus()
    return () => document.removeEventListener("keydown", onKeyDown)
  }, [open])

  useEffect(() => {
    if (!open || !bodyRef.current) return
    bodyRef.current.scrollTop = bodyRef.current.scrollHeight
  }, [messages, open])

  const close = () => {
    setOpen(false)
    triggerRef.current?.focus()
  }

  const buildReply = useCallback((mode) => {
    const analysis = analyzeCode(context.code || "", context.problem || null, context.result || null)
    const prefix = mode === "debug" && context.result?.compileError
      ? "Start with the compiler error. "
      : mode === "optimize"
        ? "Correctness first, then optimize. "
        : ""
    const tips = analysis.tips.length ? ` ${analysis.tips.join(" ")}` : ""
    return `${prefix}${analysis.title}. ${analysis.body}${tips}`
  }, [context])

  const send = useCallback((question, mode = "hint") => {
    const text = (question ?? input).trim()
    if (!text || inFlightRef.current) return
    inFlightRef.current = true
    setError("")
    setLastQuestion(text)
    setInput("")
    setPending(true)
    try {
      // One action => one user message and one mentor message, appended atomically.
      const userMessage = { id: `mentor-user-${++idRef.current}`, role: "user", text }
      const mentorMessage = { id: `mentor-reply-${++idRef.current}`, role: "mentor", text: buildReply(mode) }
      setMessages((current) => [...current, userMessage, mentorMessage])
    } catch {
      setError("Local guidance could not be generated. Please try again.")
    } finally {
      setPending(false)
      inFlightRef.current = false
    }
  }, [input, buildReply])

  const retry = () => {
    if (lastQuestion) send(lastQuestion)
  }

  if (!user) return null

  return (
    <>
      <button
        ref={triggerRef}
        type="button"
        onClick={() => setOpen(true)}
        aria-label="Open AI Code Mentor"
        title="AI Code Mentor"
        aria-expanded={open}
        className="cv-mentor-fab"
      >
        <MentorIdentity size={32} />
        <span className="cv-mentor-fab-dot" aria-hidden="true" />
      </button>

      {open && (
        <aside className="cv-mentor-drawer" role="dialog" aria-modal="false" aria-label="AI Code Mentor">
          <header className="cv-mentor-drawer-header">
            <span className="cv-mentor-icon"><MentorIdentity size={24} /></span>
            <div className="min-w-0 flex-1">
              <h2 className="cv-mentor-drawer-title">AI Code Mentor</h2>
              <p className="cv-mentor-drawer-subtitle">Local Coding Assistant</p>
            </div>
            <button type="button" onClick={close} aria-label="Close AI Code Mentor" className="cv-icon-btn">
              <X size={18} strokeWidth={2} aria-hidden="true" />
            </button>
          </header>

          <div
            ref={bodyRef}
            className="cv-mentor-drawer-body cv-mentor-scroll"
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
            {pending && <p className="cv-mentor-pending">Preparing guidance…</p>}
            {error && (
              <div className="cv-mentor-error" role="alert">
                <span className="inline-flex items-center gap-1.5"><CircleAlert size={14} aria-hidden="true" /> {error}</span>
                <button type="button" onClick={retry} className="mt-2 inline-flex items-center gap-1 font-bold underline">
                  <RotateCcw size={12} aria-hidden="true" /> Retry
                </button>
              </div>
            )}
          </div>

          <div className="cv-mentor-drawer-actions" aria-label="Mentor quick actions">
            {QUICK_ACTIONS.map(([label, mode]) => (
              <button key={mode} type="button" className="cv-mentor-mode" onClick={() => send(label, mode)}>
                {label}
              </button>
            ))}
          </div>

          <div className="cv-mentor-drawer-input">
            <label className="sr-only" htmlFor="mentor-message-input">Message the AI Code Mentor</label>
            <textarea
              id="mentor-message-input"
              ref={inputRef}
              value={input}
              onChange={(event) => setInput(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter" && !event.shiftKey) {
                  event.preventDefault()
                  send(input)
                }
              }}
              rows={2}
              aria-label="Message the AI Code Mentor"
              placeholder="Ask a question… Enter to send, Shift+Enter for a new line"
              className="cv-input cv-mentor-textarea"
            />
            <button
              type="button"
              onClick={() => send(input)}
              disabled={!input.trim() || pending}
              aria-label="Send message"
              className="cv-toolbar-button cv-toolbar-button--primary cv-mentor-send"
            >
              <Send size={14} strokeWidth={2} aria-hidden="true" />
              Send
            </button>
          </div>
          <p className="cv-mentor-notice cv-mentor-drawer-notice">
            No AI service is connected in this deployment. Local guidance only. Your code is never executed or submitted by the mentor.
          </p>
        </aside>
      )}
    </>
  )
}
