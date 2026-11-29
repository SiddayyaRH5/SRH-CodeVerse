import { useCallback, useEffect, useRef, useState } from "react"
import { CircleAlert, RotateCcw, Send, X } from "lucide-react"
import { useAuth } from "../../context/AuthContext"
import { useMentorContext } from "../../context/useMentorContext"
import { analyzeCode } from "../../utils/mentorGuidance"
import { askMentor, getMentorStatus } from "../../api/mentorApi"
import MentorIdentity from "./MentorIdentity"

const QUICK_ACTIONS = [
  ["Explain problem", "explain"],
  ["Give me a hint", "hint"],
  ["Debug my code", "debug"],
  ["Time complexity", "complexity"],
]

const GREETING = {
  id: "mentor-greeting",
  role: "mentor",
  roleLabel: "Local Coding Assistant",
  text: "Ask about your current problem, code or last submission. Choose Gemini after consent for a real AI answer, or stay in local guidance mode.",
}

const CONSENT_NOTICE =
  "Your message and any code or problem context you choose to include will be sent to Google Gemini using its free-tier API. Google may use free-tier submitted content to improve its products. Do not share passwords, API keys, tokens, personal information or confidential code."

const STATUS_LABELS = {
  idle: "Local guidance",
  connecting: "Connecting",
  connected: "Connected · Gemini",
  quota_exhausted: "Free-tier limit reached",
  configuration_unavailable: "Configuration unavailable",
  local: "Local guidance",
  error: "Connection problem",
}

function mapProviderError(error) {
  const status = error?.response?.status
  if (status === 429) return { status: "quota_exhausted", message: "Free-tier limit reached. Try again later or use local guidance." }
  if (status === 401 || status === 403 || status === 404 || status === 503) {
    return { status: "configuration_unavailable", message: "Gemini is not configured for this server. Use local guidance instead." }
  }
  return { status: "error", message: "Network problem. Check your connection or use local guidance." }
}

export default function AIMentorDrawer() {
  const { user } = useAuth()
  const { context } = useMentorContext()
  const [open, setOpen] = useState(false)
  const [input, setInput] = useState("")
  const [messages, setMessages] = useState([GREETING])
  const [pending, setPending] = useState(false)
  const [error, setError] = useState("")
  const [lastQuestion, setLastQuestion] = useState("")
  const [connectionStatus, setConnectionStatus] = useState("idle")
  const [backendConfigured, setBackendConfigured] = useState(null)
  const [statusReason, setStatusReason] = useState("")
  const [useGemini, setUseGemini] = useState(false)
  const [consentAccepted, setConsentAccepted] = useState(false)
  const [shareContext, setShareContext] = useState(false)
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
        const configured = Boolean(data.configured)
        setBackendConfigured(configured)
        setStatusReason(data.reason || "")
        if (!configured) setConnectionStatus("configuration_unavailable")
      })
      .catch(() => {
        if (!active) return
        setBackendConfigured(false)
        setStatusReason("configuration_unavailable")
      })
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

  const localReply = useCallback((action) => {
    const analysis = analyzeCode(context.code || "", context.problem || null, context.result || null)
    if (action === "debug") return `Check the first failing case. ${analysis.tips.join(" ")}`
    if (action === "complexity") return `Correctness first, then complexity. ${analysis.tips.join(" ")}`
    if (action === "explain") return analysis.body
    return `${analysis.title}. ${analysis.body} ${analysis.tips.join(" ")}`.trim()
  }, [context])

  const buildHistory = useCallback(() => messagesRef.current
      .filter((message) => message.id !== GREETING.id)
      .slice(-8)
      .map((message) => ({ role: message.role, content: message.text })),
  [])

  const buildContext = useCallback(() => ({
    problemTitle: context.problem?.title || "",
    problemStatement: context.problem?.description || "",
    programmingLanguage: context.code ? "java" : "",
    sourceCode: context.code || "",
    executionResult: context.result ? JSON.stringify(context.result) : "",
    compilerError: context.result?.compileError || "",
    selectedContext: "mentor drawer",
  }), [context])

  const send = useCallback(async (question, action = "general") => {
    const text = (question ?? input).trim()
    if (!text || inFlightRef.current) return
    inFlightRef.current = true
    const configUnavailable = useGemini && backendConfigured === false
    const realRequest = useGemini && consentAccepted && !configUnavailable
    setError("")
    setLastQuestion(text)
    setInput("")
    setPending(true)
    setConnectionStatus(configUnavailable ? "configuration_unavailable" : realRequest ? "connecting" : "local")

    const userMessage = {
      id: `mentor-user-${++idRef.current}`,
      role: "user",
      source: realRequest ? "gemini" : "local",
      text,
    }
    setMessages((current) => [...current, userMessage])

    let replyText
    let source = "local"
    try {
      if (realRequest) {
        const response = await askMentor({
          message: text,
          mentorAction: action,
          consentAccepted: true,
          shareContext,
          history: buildHistory(),
          context: shareContext ? buildContext() : undefined,
        })
        const data = response.data || {}
        replyText = data.reply || "The mentor returned an empty answer."
        source = "gemini"
        setConnectionStatus(data.status || "connected")
      } else {
        replyText = localReply(action)
        setConnectionStatus("local")
      }
    } catch (requestError) {
      const mapped = mapProviderError(requestError)
      setConnectionStatus(mapped.status)
      setError(mapped.message)
      // Honest fallback: local guidance, clearly labelled as such.
      replyText = localReply(action)
    } finally {
      setMessages((current) => [
        ...current,
        {
          id: `mentor-reply-${++idRef.current}`,
          role: "mentor",
          source,
          text: replyText,
        },
      ])
      setPending(false)
      inFlightRef.current = false
    }
  }, [input, useGemini, consentAccepted, shareContext, backendConfigured, buildHistory, buildContext, localReply])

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
            <span className={`cv-mentor-status cv-mentor-status--${connectionStatus}`} role="status">
              {STATUS_LABELS[connectionStatus] || "Local guidance"}
            </span>
            <button type="button" onClick={close} aria-label="Close AI Code Mentor" className="cv-icon-btn">
              <X size={18} strokeWidth={2} aria-hidden="true" />
            </button>
          </header>

          <div className="cv-mentor-consent">
            <div className="cv-mentor-mode-row" aria-label="Mentor mode">
              <button type="button" className="cv-mentor-mode" aria-pressed={!useGemini} onClick={() => { setUseGemini(false); setConnectionStatus("local") }}>
                Local
              </button>
              <button
                type="button"
                className="cv-mentor-mode"
                aria-pressed={useGemini}
                onClick={() => {
                  setUseGemini(true)
                  setConnectionStatus(backendConfigured === false ? "configuration_unavailable" : "idle")
                }}
              >
                Gemini (free tier)
              </button>
            </div>
            {useGemini && backendConfigured === false && (
              <p className="cv-mentor-unavailable" role="status" data-reason={statusReason}>
                Gemini is not configured on this server. Local coding guidance is available.
              </p>
            )}
            {useGemini && (
              <div className="cv-mentor-consent-body">
                <p className="cv-mentor-notice">{CONSENT_NOTICE}</p>
                <label className="cv-mentor-check">
                  <input
                    type="checkbox"
                    checked={consentAccepted}
                    onChange={(event) => setConsentAccepted(event.target.checked)}
                  />
                  <span>I consent to sending my message to Google Gemini (free tier).</span>
                </label>
                <label className="cv-mentor-check">
                  <input
                    type="checkbox"
                    checked={shareContext}
                    disabled={!consentAccepted}
                    onChange={(event) => setShareContext(event.target.checked)}
                  />
                  <span>Include my current problem/code/result context.</span>
                </label>
                <p className="cv-mentor-consent-hint">
                  You can withdraw consent any time by unchecking the box or switching to Local.
                </p>
              </div>
            )}
          </div>

          <div
            ref={bodyRef}
            className="cv-mentor-drawer-body cv-mentor-scroll"
            role="log"
            aria-live="polite"
            aria-label="Mentor conversation"
          >
            {messages.map((message) => (
              <div key={message.id} className="cv-mentor-message-group">
                <div className={`cv-mentor-bubble cv-mentor-bubble--${message.role}`}>
                  {message.text}
                </div>
                <span className="cv-mentor-source">
                  {message.source === "gemini" ? "Gemini" : "Local guidance"}
                </span>
              </div>
            ))}
            {pending && <p className="cv-mentor-pending">Preparing guidance…</p>}
            {error && (
              <div className="cv-mentor-error" role="alert">
                <span className="inline-flex items-center gap-1.5"><CircleAlert size={14} aria-hidden="true" /> {error}</span>
                <button type="button" onClick={retry} className="mt-2 inline-flex items-center gap-1 font-bold underline">
                  <RotateCcw size={12} aria-hidden="true" /> Retry with local guidance
                </button>
              </div>
            )}
          </div>

          <div className="cv-mentor-drawer-actions" aria-label="Mentor quick actions">
            {QUICK_ACTIONS.map(([label, action]) => (
              <button key={action} type="button" className="cv-mentor-mode" onClick={() => send(label, action)}>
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
            {connectionStatus === "configuration_unavailable" || (useGemini && backendConfigured === false)
              ? "Gemini is not configured on this server. Local coding guidance is available."
              : connectionStatus === "quota_exhausted"
                ? "Free-tier limit reached. Local coding guidance is available; no paid fallback is used."
                : connectionStatus === "connected"
                  ? "Gemini free tier is active. Your message is sent to Google; code/context only if you enabled sharing."
                  : connectionStatus === "connecting"
                    ? "Connecting to Gemini… no message has been sent yet. Consent and context-sharing safeguards remain active."
                    : connectionStatus === "error"
                      ? "Gemini is temporarily unavailable. Local coding guidance is available."
                      : "No AI service is connected in this deployment. Local guidance only. Your code is never executed or submitted by the mentor."}
          </p>
        </aside>
      )}
    </>
  )
}
