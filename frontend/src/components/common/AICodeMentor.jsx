import { useEffect, useMemo, useRef, useState } from "react"
import { ChevronDown, Send, Trash2 } from "lucide-react"
import MentorIdentity from "./MentorIdentity"
import MentorMarkdown from "./MentorMarkdown"
import { buildMentorReply, MENTOR_MODES, MENTOR_QUICK_ACTIONS } from "./mentorIntent"

const GREETING = {
  id: "inline-mentor-greeting",
  role: "mentor",
  text: "Ask about your current problem, code or last submission. I can give progressive hints, debug + optimize, explain concepts + problem details, or help you prepare for interviews.",
  source: "Built-in answer",
}

/**
 * Compact but complete Practice-page AI Mentor.
 * All answers are honestly marked built-in; live Gemini/Groq + privacy controls
 * remain in the shared AI Code Mentor drawer without duplicating providers.
 * Preserves intent matching, actual problem/code context, no execution claims.
 */
export default function AICodeMentor({ code, problem, result, language = "java", problemKey = null }) {
  const [open, setOpen] = useState(false)
  const [expanded, setExpanded] = useState(false)
  const [mode, setMode] = useState("hint")
  const [question, setQuestion] = useState("")
  const [messages, setMessages] = useState([GREETING])
  const idRef = useRef(0)
  const inFlightRef = useRef(false)
  const bodyRef = useRef(null)
  const stickToBottomRef = useRef(true)

  const problemScopeKey = String(problemKey ?? problem?.id ?? problem?.title ?? "no-problem")
  const scopeKey = `${problemScopeKey}::${String(language || "").toLowerCase()}`
  const scopeKeyRef = useRef(scopeKey)
  scopeKeyRef.current = scopeKey
  const currentModeLabel = MENTOR_MODES.find(([value]) => value === mode)?.[1] || "Get a hint"
  const hasConversation = messages.some((message) => message.role === "user")
  const predefinedSuggestions = useMemo(() => {
    const base = ["Get a hint", "Explain this problem", "What edge cases should I test?", "What approach should I consider?"]
    return base.slice(0, 4)
  }, [])

  // A problem switch cancels stale local state; never carry another problem's Q&A.
  useEffect(() => {
    idRef.current = 0
    inFlightRef.current = false
    setMessages([GREETING])
    setQuestion("")
    setMode("hint")
    setExpanded(false)
    stickToBottomRef.current = true
  }, [scopeKey])

  useEffect(() => {
    if (!open || !bodyRef.current || !stickToBottomRef.current) return
    bodyRef.current.scrollTop = bodyRef.current.scrollHeight
  }, [messages, open])

  const handleConversationScroll = () => {
    const element = bodyRef.current
    if (!element) return
    const distanceFromBottom = element.scrollHeight - element.scrollTop - element.clientHeight
    stickToBottomRef.current = distanceFromBottom < 48
  }

  const submitQuestion = (questionArg = null, selectedMode = mode, actionType = null) => {
    const text = (typeof questionArg === "string" ? questionArg : question).trim()
    if (!text || inFlightRef.current) return

    inFlightRef.current = true
    const requestScope = scopeKey
    const userMessage = { id: `inline-user-${++idRef.current}`, role: "user", text }
    const mentorMessage = {
      id: `inline-reply-${++idRef.current}`,
      role: "mentor",
      source: "Built-in answer",
      text: buildMentorReply({
        question: text,
        mode: selectedMode,
        actionType,
        code,
        problem,
        result,
        language,
      }),
    }

    // Keep history scoped + stable; append rather than erase previous answers.
    if (scopeKeyRef.current === requestScope) {
      setMessages((current) => scopeKeyRef.current === requestScope
        ? [...current.slice(-24), userMessage, mentorMessage]
        : current)
      setQuestion("")
      setMode(selectedMode)
    }
    inFlightRef.current = false
  }

  const clearConversation = () => {
    if (inFlightRef.current) return
    setMessages([GREETING])
    setQuestion("")
    setMode("hint")
    stickToBottomRef.current = true
  }

  return (
    <section className={`cv-mentor cv-ai-mentor mt-5${expanded ? " cv-mentor--expanded" : ""}${open ? " cv-mentor--open" : ""}`}>
      <div className="cv-mentor-header-row">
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
              <span className="block text-sm text-[var(--cv-muted)]">
                Built-in guidance · {currentModeLabel}
              </span>
            </span>
          </span>
          <ChevronDown
            size={18}
            strokeWidth={2}
            aria-hidden="true"
            className={`text-emerald-500 transition-transform${open ? " rotate-180" : ""}`}
          />
        </button>
        {open && (
          <div className="cv-mentor-header-actions">
            <button
              type="button"
              onClick={() => setExpanded((v) => !v)}
              aria-label={expanded ? "Collapse mentor" : "Expand mentor"}
              title={expanded ? "Collapse mentor" : "Expand mentor"}
              className="cv-mentor-header-action"
            >
              {expanded ? "Collapse" : "Expand"}
            </button>
            <button type="button" onClick={clearConversation} aria-label="Clear conversation" title="Clear conversation" className="cv-mentor-header-action">
              <Trash2 size={15} strokeWidth={2} aria-hidden="true" />
            </button>
          </div>
        )}
      </div>

      {open && (
        <div className="cv-mentor-panel">
          <div className="cv-mentor-mode-row" role="group" aria-label="Mentor quick actions">
            {MENTOR_QUICK_ACTIONS.map(({ actionType, mode: actionMode, label, question: actionQuestion }) => (
              <button
                key={actionType}
                type="button"
                data-mentor-action={actionType}
                aria-pressed={mode === actionMode}
                onClick={() => { setMode(actionMode); submitQuestion(actionQuestion, actionMode, actionType) }}
                className="cv-mentor-mode"
              >
                {label}
              </button>
            ))}
          </div>

          {!hasConversation && (
            <div className="cv-mentor-suggestions cv-mentor-predefined" aria-label="Suggested questions">
              {predefinedSuggestions.map((suggestion) => (
                <button
                  key={suggestion}
                  type="button"
                  className="cv-mentor-suggestion"
                  onClick={() => {
                    const actionType =
                      suggestion === "Get a hint" ? "hint" :
                      suggestion === "Explain this problem" ? "concept" :
                      suggestion === "What edge cases should I test?" || suggestion === "What approach should I consider?" ? "hint" : null
                    const actionMode = actionType === "concept" ? "concept" : actionType === "hint" ? "hint" : mode
                    submitQuestion(suggestion, actionMode, actionType)
                  }}
                >
                  <Send size={11} aria-hidden="true" /> {suggestion}
                </button>
              ))}
            </div>
          )}

          <div
            ref={bodyRef}
            className="cv-mentor-message cv-mentor-scroll cv-mentor-thread cv-mentor-conversation"
            role="log"
            aria-live="polite"
            aria-label="Mentor conversation"
            tabIndex={0}
            onScroll={handleConversationScroll}
          >
            {messages.map((message) => (
              <div key={message.id} className={`cv-mentor-message-group cv-mentor-message-group--${message.role}`}>
                <div className={`cv-mentor-bubble cv-mentor-bubble--${message.role}`}>
                  {message.role === "user" ? message.text : <MentorMarkdown text={message.text} />}
                </div>
                {message.role === "user" ? (
                  <span className="cv-mentor-source">You</span>
                ) : (
                  <span className="cv-mentor-source">{message.source || "Built-in answer"}</span>
                )}
              </div>
            ))}
          </div>

          <form
            className="cv-mentor-drawer-input cv-mentor-composer"
            onSubmit={(event) => { event.preventDefault(); submitQuestion() }}
          >
            <label className="sr-only" htmlFor="inline-mentor-message-input">Message the AI Code Mentor</label>
            <textarea
              id="inline-mentor-message-input"
              value={question}
              onChange={(event) => setQuestion(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === "Enter" && !event.shiftKey && !event.isComposing) {
                  event.preventDefault()
                  submitQuestion()
                }
              }}
              rows={2}
              aria-label="Message the AI Code Mentor"
              placeholder="Ask a question… Enter to send, Shift+Enter for a new line"
              className="cv-input cv-mentor-textarea"
            />
            <button type="submit" disabled={!question.trim()} aria-label="Send message" className="cv-toolbar-button cv-toolbar-button--primary inline-flex items-center gap-1.5 disabled:opacity-50 cv-mentor-send">
              <Send size={14} strokeWidth={2} aria-hidden="true" />
              Send
            </button>
          </form>

          <details className="cv-mentor-settings cv-mentor-privacy-pointer">
            <summary className="cv-mentor-settings-summary">Privacy &amp; live AI</summary>
            <p className="cv-mentor-notice">
              This panel uses built-in, intent-matched guidance. For optional Gemini/Groq live AI, use the AI Code Mentor drawer; choose <strong>Allow live AI for my questions (free tier)</strong> + <strong>Share my current problem/code/result</strong> there. Context is shared only with your explicit consent. Never share passwords, API keys, tokens, personal information or confidential code.
            </p>
          </details>

          <p className="cv-mentor-notice">
            Built-in response. No source code is executed or sent by this mentor. Current problem + code are used only to answer your in-app question.
          </p>
        </div>
      )}
    </section>
  )
}
