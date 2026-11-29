import { useCallback, useEffect, useRef, useState } from "react"
import { Check, CircleAlert, Copy, RotateCcw, Send, Sparkles, Trash2, X } from "lucide-react"
import { useAuth } from "../../context/AuthContext"
import { useMentorContext } from "../../context/useMentorContext"
import { askHybridMentor, getMentorStatus, getMentorTopics } from "../../api/mentorApi"
import MentorIdentity from "./MentorIdentity"

const CATEGORIES = ["Java", "DSA", "SQL", "Spring Boot", "React", "Interview", "Career"]
const DEFAULT_SUGGESTIONS = [
  "Explain Java OOP with examples.",
  "Give me 5 Java interview questions.",
  "Explain SQL joins.",
  "Help me solve an array problem.",
  "Explain Spring Boot architecture.",
  "Create a DSA learning roadmap.",
  "Explain React hooks.",
]
const WELCOME = "Hi! I'm your SRH AI Mentor. I can help you learn Java, DSA, SQL, Spring Boot, React and prepare for technical interviews. Choose a topic or ask me a question."
const CONSENT_NOTICE =
  "Your message and any code or problem context you choose to include will be sent to Google Gemini or Groq using a free-tier API. Google may use free-tier submitted content to improve its products. Do not share passwords, API keys, tokens, personal information or confidential code."

function mapError(error) {
  const status = error?.response?.status
  if (status === 429) return "Free-tier limit reached. Built-in answers are still available."
  if (status === 401 || status === 403 || status === 404 || status === 503) {
    return "Live AI is not configured. Built-in answers are still available."
  }
  return "Connection problem. Built-in answers are still available."
}

export default function AIMentorDrawer() {
  const { user } = useAuth()
  const { context } = useMentorContext()
  const [open, setOpen] = useState(false)
  const [input, setInput] = useState("")
  const [messages, setMessages] = useState([
    { id: "welcome", role: "mentor", source: "faq", label: "Built-in answer", text: WELCOME },
  ])
  const [pending, setPending] = useState(false)
  const [error, setError] = useState("")
  const [status, setStatus] = useState("local")
  const [categories, setCategories] = useState(CATEGORIES)
  const [suggestions, setSuggestions] = useState(DEFAULT_SUGGESTIONS)
  const [selectedCategory, setSelectedCategory] = useState("")
  const [consentAccepted, setConsentAccepted] = useState(false)
  const [shareContext, setShareContext] = useState(false)
  const [copiedId, setCopiedId] = useState(null)

  const idRef = useRef(0)
  const inFlightRef = useRef(false)
  const inputRef = useRef(null)
  const triggerRef = useRef(null)
  const bodyRef = useRef(null)
  const messagesRef = useRef(messages)

  useEffect(() => { messagesRef.current = messages }, [messages])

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
    if (!open) return undefined
    let active = true
    getMentorStatus()
      .then((response) => {
        if (!active) return
        const data = response.data || {}
        const live = Boolean(data.groqConfigured || data.geminiConfigured || data.configured)
        setStatus(live ? "live" : "local")
      })
      .catch(() => { if (active) setStatus("local") })
    getMentorTopics()
      .then((response) => {
        if (!active) return
        const data = response.data || {}
        if (Array.isArray(data.categories) && data.categories.length) setCategories(data.categories)
        if (Array.isArray(data.suggestions) && data.suggestions.length) setSuggestions(data.suggestions)
      })
      .catch(() => {})
    return () => { active = false }
  }, [open])

  useEffect(() => {
    if (!open || !bodyRef.current) return
    bodyRef.current.scrollTop = bodyRef.current.scrollHeight
  }, [messages, open])

  const close = () => {
    setOpen(false)
    triggerRef.current?.focus()
  }

  const history = useCallback(() => messagesRef.current
      .filter((message) => message.id !== "welcome")
      .slice(-8)
      .map((message) => ({ role: message.role, content: message.text })), [])

  const send = useCallback(async (question) => {
    const text = (question ?? input).trim()
    if (!text || inFlightRef.current) return
    inFlightRef.current = true
    setError("")
    setInput("")
    setPending(true)
    const userMessage = { id: `mentor-user-${++idRef.current}`, role: "user", text }
    setMessages((current) => [...current, userMessage])
    try {
      const response = await askHybridMentor({
        message: text,
        mentorAction: "general",
        consentAccepted,
        shareContext: consentAccepted && shareContext,
        history: history(),
        context: consentAccepted && shareContext ? {
          problemTitle: context.problem?.title || "",
          problemStatement: context.problem?.description || "",
          sourceCode: context.code || "",
          executionResult: context.result ? JSON.stringify(context.result) : "",
          compilerError: context.result?.compileError || "",
        } : undefined,
      })
      const data = response.data || {}
      setMessages((current) => [
        ...current,
        {
          id: `mentor-reply-${++idRef.current}`,
          role: "mentor",
          source: data.source || "faq",
          label: data.label || "Built-in answer",
          text: data.answer || "I could not produce an answer. Please try another question.",
          notice: data.notice || "",
          suggestions: data.suggestions || [],
        },
      ])
      if (data.source && data.source !== "faq") setStatus("live")
    } catch (requestError) {
      setError(mapError(requestError))
      setMessages((current) => [
        ...current,
        {
          id: `mentor-reply-${++idRef.current}`,
          role: "mentor",
          source: "faq",
          label: "Built-in answer",
          text: "Live AI is unavailable right now. Please try again, or choose one of the suggested questions for a built-in answer.",
        },
      ])
    } finally {
      setPending(false)
      inFlightRef.current = false
    }
  }, [input, consentAccepted, shareContext, history, context])

  const copyAnswer = async (message) => {
    try {
      await navigator.clipboard.writeText(message.text)
      setCopiedId(message.id)
    } catch {
      setError("Copy failed. Select the text and copy manually.")
    }
  }

  const clearConversation = () => {
    if (inFlightRef.current) return
    setMessages([{ id: "welcome", role: "mentor", source: "faq", label: "Built-in answer", text: WELCOME }])
    setError("")
    setCopiedId(null)
  }

  const chooseCategory = (category) => {
    setSelectedCategory(category)
    getMentorTopics({ category })
      .then((response) => {
        const next = response.data?.suggestions
        if (Array.isArray(next) && next.length) setSuggestions(next)
      })
      .catch(() => {})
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
            <span className={`cv-mentor-status cv-mentor-status--${status}`} role="status">
              {status === "live" ? "Live AI" : "Built-in FAQ"}
            </span>
            <button type="button" onClick={clearConversation} aria-label="Clear conversation" className="cv-icon-btn" title="Clear conversation">
              <Trash2 size={16} strokeWidth={2} aria-hidden="true" />
            </button>
            <button type="button" onClick={close} aria-label="Close AI Code Mentor" className="cv-icon-btn">
              <X size={18} strokeWidth={2} aria-hidden="true" />
            </button>
          </header>

          <div className="cv-mentor-topics">
            <div className="cv-mentor-chips" aria-label="Mentor categories">
              {categories.map((category) => (
                <button
                  key={category}
                  type="button"
                  className="cv-mentor-chip"
                  aria-pressed={selectedCategory === category}
                  onClick={() => chooseCategory(category)}
                >
                  {category}
                </button>
              ))}
            </div>
            <div className="cv-mentor-suggestions" aria-label="Suggested questions">
              {suggestions.slice(0, 4).map((question) => (
                <button key={question} type="button" className="cv-mentor-suggestion" onClick={() => send(question)}>
                  <Sparkles size={12} aria-hidden="true" /> {question}
                </button>
              ))}
            </div>
          </div>

          <div ref={bodyRef} className="cv-mentor-drawer-body cv-mentor-scroll" role="log" aria-live="polite" aria-label="Mentor conversation">
            {messages.map((message) => (
              <div key={message.id} className="cv-mentor-message-group">
                <div className={`cv-mentor-bubble cv-mentor-bubble--${message.role}`}>{message.text}</div>
                <div className="cv-mentor-message-meta">
                  <span className="cv-mentor-source">{message.label || (message.role === "user" ? "You" : "Built-in answer")}</span>
                  {message.role === "mentor" && message.id !== "welcome" && (
                    <button type="button" className="cv-mentor-copy" onClick={() => copyAnswer(message)} aria-label="Copy answer">
                      {copiedId === message.id ? <Check size={12} aria-hidden="true" /> : <Copy size={12} aria-hidden="true" />}
                    </button>
                  )}
                </div>
                {message.notice && <p className="cv-mentor-notice">{message.notice}</p>}
              </div>
            ))}
            {pending && <p className="cv-mentor-pending">Preparing an answer…</p>}
            {error && (
              <div className="cv-mentor-error" role="alert">
                <span className="inline-flex items-center gap-1.5"><CircleAlert size={14} aria-hidden="true" /> {error}</span>
                <button type="button" onClick={() => send(input)} className="mt-2 inline-flex items-center gap-1 font-bold underline">
                  <RotateCcw size={12} aria-hidden="true" /> Retry
                </button>
              </div>
            )}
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
            <button type="button" onClick={() => send(input)} disabled={!input.trim() || pending} aria-label="Send message" className="cv-toolbar-button cv-toolbar-button--primary cv-mentor-send">
              <Send size={14} strokeWidth={2} aria-hidden="true" /> Send
            </button>
          </div>

          <div className="cv-mentor-consent">
            <label className="cv-mentor-check">
              <input type="checkbox" checked={consentAccepted} onChange={(event) => setConsentAccepted(event.target.checked)} />
              <span>Allow live AI for my questions (free tier)</span>
            </label>
            <label className="cv-mentor-check">
              <input type="checkbox" checked={shareContext} disabled={!consentAccepted} onChange={(event) => setShareContext(event.target.checked)} />
              <span>Share my current problem/code/result</span>
            </label>
            <p className="cv-mentor-notice cv-mentor-drawer-notice">
              {consentAccepted
                ? "Live AI is enabled with your consent. Built-in answers remain available."
                : CONSENT_NOTICE}
            </p>
          </div>
        </aside>
      )}
    </>
  )
}
