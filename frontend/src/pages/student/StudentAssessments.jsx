import { useCallback, useEffect, useRef, useState } from "react"
import { useParams } from "react-router-dom"
import {
  getStudentAssessment,
  getStudentAssessmentResults,
  listStudentAssessments,
  saveAssessmentAnswer,
  startAssessmentAttempt,
  submitAssessmentAttempt,
} from "../../api/assessmentApi"
import ConfirmModal from "../../components/common/ConfirmModal"
import EmptyState from "../../components/common/EmptyState"
import { SkeletonList } from "../../components/common/Skeleton"
import { useToast } from "../../context/ToastContext"

const AVAILABILITY_BADGE = {
  OPEN: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300",
  UPCOMING: "bg-slate-400/15 text-slate-300",
  CLOSED: "bg-red-400/15 text-red-300",
}

function formatTime(seconds) {
  if (seconds == null) return "--:--"
  const safe = Math.max(0, seconds)
  const minutes = Math.floor(safe / 60)
  return `${String(minutes).padStart(2, "0")}:${String(safe % 60).padStart(2, "0")}`
}

function emptyAnswer() {
  return { selectedOptions: [], answerText: "", markedForReview: false }
}

function StudentAssessments() {
  const { slug } = useParams()
  const { showToast } = useToast()
  const [assessments, setAssessments] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [selected, setSelected] = useState(null)
  const [attempt, setAttempt] = useState(null)
  const [answers, setAnswers] = useState({})
  const [currentIndex, setCurrentIndex] = useState(0)
  const [remaining, setRemaining] = useState(null)
  const [saving, setSaving] = useState(false)
  const [confirmSubmit, setConfirmSubmit] = useState(false)
  const [result, setResult] = useState(null)
  const [history, setHistory] = useState([])
  const autoSubmittedRef = useRef(false)

  const load = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listStudentAssessments(slug)
      setAssessments(response.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load assessments.")
    } finally {
      setLoading(false)
    }
  }, [slug])

  useEffect(() => { load() }, [load])

  const open = async (assessmentId) => {
    setError("")
    setResult(null)
    setAttempt(null)
    try {
      const [detail, results] = await Promise.all([
        getStudentAssessment(slug, assessmentId),
        getStudentAssessmentResults(slug, assessmentId),
      ])
      setSelected(detail.data)
      setHistory(results.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load the assessment.")
    }
  }

  const beginAttempt = async (assessmentId) => {
    setError("")
    try {
      const response = await startAssessmentAttempt(slug, assessmentId)
      const data = response.data
      setResult(null)
      setAttempt(data)
      setAnswers(Object.fromEntries((data.savedAnswers || []).map((answer) => [
        answer.questionId,
        { selectedOptions: answer.selectedOptions || [], answerText: answer.answerText || "", markedForReview: Boolean(answer.markedForReview) },
      ])))
      setCurrentIndex(0)
      autoSubmittedRef.current = false
    } catch (err) {
      setError(err.response?.data?.message || "Could not start the attempt.")
    }
  }

  // Reload an in-progress attempt (resume after refresh).

  const saveCurrent = async () => {
    if (!attempt || !currentQuestion) return
    const answer = answers[currentQuestion.id] || emptyAnswer()
    await saveAssessmentAnswer(slug, attempt.assessmentId, attempt.id, {
      questionId: currentQuestion.id,
      selectedOptions: answer.selectedOptions || [],
      answerText: answer.answerText || "",
      markedForReview: Boolean(answer.markedForReview),
    })
  }

  const submit = async (auto = false) => {
    if (!attempt || saving) return
    setSaving(true)
    setError("")
    try {
      await saveCurrent().catch(() => {})
      const response = await submitAssessmentAttempt(slug, attempt.assessmentId, attempt.id)
      setResult(response.data)
      setAttempt(null)
      setConfirmSubmit(false)
      showToast?.(auto ? "Time is up. Your assessment was submitted." : "Assessment submitted.", "success")
      await load()
      if (selected) {
        const results = await getStudentAssessmentResults(slug, selected.id)
        setHistory(results.data || [])
      }
    } catch (err) {
      setError(err.response?.data?.message || "Could not submit the assessment.")
    } finally {
      setSaving(false)
    }
  }

  // Display timer only: the server deadline is authoritative.
  useEffect(() => {
    if (!attempt || attempt.status !== "IN_PROGRESS" || !attempt.deadlineAt) return undefined
    const tick = () => {
      const seconds = Math.max(0, Math.floor((new Date(attempt.deadlineAt).getTime() - Date.now()) / 1000))
      setRemaining(seconds)
      if (seconds === 0 && !autoSubmittedRef.current) {
        autoSubmittedRef.current = true
        submit(true)
      }
    }
    tick()
    const timer = setInterval(tick, 1000)
    return () => clearInterval(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [attempt])

  const currentQuestion = attempt?.questions?.[currentIndex]
  const currentAnswer = currentQuestion ? (answers[currentQuestion.id] || emptyAnswer()) : emptyAnswer()

  const patchAnswer = (questionId, patch) =>
    setAnswers((previous) => ({
      ...previous,
      [questionId]: { ...emptyAnswer(), ...previous[questionId], ...patch },
    }))

  const toggleOption = (question, option) => {
    const existing = answers[question.id]?.selectedOptions || []
    const selectedOptions = question.type === "MULTIPLE_SELECT"
      ? (existing.includes(option) ? existing.filter((value) => value !== option) : [...existing, option])
      : [option]
    patchAnswer(question.id, { selectedOptions })
  }

  const answeredCount = attempt ? attempt.questions.filter((question) => {
    const answer = answers[question.id]
    return answer && ((answer.selectedOptions || []).length > 0 || (answer.answerText || "").trim())
  }).length : 0

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-4xl px-4 py-8">
        <p className="cv-kicker">COURSE WORK</p>
        <h1 className="mt-1 text-[26px] font-black tracking-tight">
          Assessments <span className="text-[var(--cv-muted)]">· {slug}</span>
        </h1>

        {error && (
          <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        {/* Attempt workspace */}
        {attempt && attempt.status === "IN_PROGRESS" && currentQuestion && (
          <div className="mt-4 space-y-4">
            <div className="cv-panel flex flex-wrap items-center justify-between gap-2 rounded-2xl p-3">
              <div>
                <p className="text-[14px] font-black">{attempt.assessmentTitle}</p>
                <p className="text-[11px] text-[var(--cv-muted)]">Attempt {attempt.attemptNumber} · {answeredCount}/{attempt.questions.length} answered</p>
              </div>
              <span className={`rounded-full px-3 py-1 font-mono text-[13px] font-bold ${remaining != null && remaining < 60 ? "bg-red-400/20 text-red-300" : "bg-emerald-500/15 text-emerald-800 dark:text-emerald-200"}`}
                aria-live="polite" aria-label="Time remaining">
                ⏱ {formatTime(remaining)}
              </span>
            </div>

            <div className="flex flex-wrap gap-1.5" aria-label="Question navigator">
              {attempt.questions.map((question, index) => {
                const answer = answers[question.id]
                const answered = answer && ((answer.selectedOptions || []).length > 0 || (answer.answerText || "").trim())
                return (
                  <button key={question.id} type="button" onClick={() => setCurrentIndex(index)}
                    aria-label={`Question ${index + 1}${answered ? " (answered)" : ""}${answer?.markedForReview ? " (marked)" : ""}`}
                    className={`h-8 w-8 rounded-lg border text-[11px] font-bold transition ${
                      index === currentIndex ? "border-emerald-400 bg-emerald-500/20"
                        : answered ? "border-emerald-400/50 bg-emerald-400/10 text-emerald-300"
                          : "border-[var(--cv-border)] text-[var(--cv-muted)]"
                    } ${answer?.markedForReview ? "ring-1 ring-amber-400" : ""}`}>
                    {index + 1}
                  </button>
                )
              })}
            </div>

            <article className="cv-panel rounded-2xl p-4">
              <div className="flex items-start justify-between gap-2">
                <p className="text-[15px] font-bold">{currentIndex + 1}. {currentQuestion.prompt}</p>
                <span className="shrink-0 text-[11px] text-[var(--cv-muted)]">{currentQuestion.marks} mark(s)</span>
              </div>

              <div className="mt-3">
                {(currentQuestion.type === "SINGLE_CHOICE" || currentQuestion.type === "TRUE_FALSE") && (
                  <div className="space-y-2">
                    {(currentQuestion.options || []).map((option) => (
                      <label key={option} className="flex cursor-pointer items-center gap-2 rounded-xl border border-[var(--cv-border)] p-2.5 text-[13px] hover:border-emerald-400/50">
                        <input type="radio" name={`question-${currentQuestion.id}`} className="cv-check"
                          checked={(currentAnswer.selectedOptions || []).includes(option)}
                          onChange={() => toggleOption(currentQuestion, option)} />
                        {option}
                      </label>
                    ))}
                  </div>
                )}
                {currentQuestion.type === "MULTIPLE_SELECT" && (
                  <div className="space-y-2">
                    {(currentQuestion.options || []).map((option) => (
                      <label key={option} className="flex cursor-pointer items-center gap-2 rounded-xl border border-[var(--cv-border)] p-2.5 text-[13px] hover:border-emerald-400/50">
                        <input type="checkbox" className="cv-check"
                          checked={(currentAnswer.selectedOptions || []).includes(option)}
                          onChange={() => toggleOption(currentQuestion, option)} />
                        {option}
                      </label>
                    ))}
                  </div>
                )}
                {(currentQuestion.type === "SHORT_ANSWER" || currentQuestion.type === "FILL_BLANK") && (
                  currentQuestion.type === "SHORT_ANSWER" ? (
                    <textarea rows={5} className="cv-input !py-2 text-sm" value={currentAnswer.answerText || ""}
                      onChange={(event) => patchAnswer(currentQuestion.id, { answerText: event.target.value })}
                      placeholder="Write your answer…" aria-label="Your answer" />
                  ) : (
                    <input className="cv-input !py-2 text-sm" value={currentAnswer.answerText || ""}
                      onChange={(event) => patchAnswer(currentQuestion.id, { answerText: event.target.value })}
                      placeholder="Your answer" aria-label="Your answer" />
                  )
                )}
              </div>

              <div className="mt-3 flex flex-wrap items-center gap-2 text-[12px]">
                <label className="flex items-center gap-2 text-[var(--cv-muted)]">
                  <input type="checkbox" className="cv-check" checked={Boolean(currentAnswer.markedForReview)}
                    onChange={(event) => patchAnswer(currentQuestion.id, { markedForReview: event.target.checked })} />
                  Mark for review
                </label>
                <button type="button" onClick={() => saveCurrent().then(() => showToast?.("Answer saved.", "success")).catch((err) => setError(err.response?.data?.message || "Could not save the answer."))}
                  className="cv-secondary-btn !px-3 !py-1.5">
                  Save answer
                </button>
                <button type="button" onClick={() => setCurrentIndex((index) => Math.max(0, index - 1))}
                  disabled={currentIndex === 0} className="cv-secondary-btn !px-3 !py-1.5 disabled:opacity-40">← Previous</button>
                <button type="button" onClick={() => setCurrentIndex((index) => Math.min(attempt.questions.length - 1, index + 1))}
                  disabled={currentIndex === attempt.questions.length - 1} className="cv-secondary-btn !px-3 !py-1.5 disabled:opacity-40">Next →</button>
                <button type="button" onClick={() => setConfirmSubmit(true)}
                  className="cv-primary-btn ml-auto !px-4 !py-1.5">Submit assessment</button>
              </div>
            </article>
          </div>
        )}

        {/* Attempt already submitted */}
        {attempt && attempt.status !== "IN_PROGRESS" && (
          <div className="cv-panel mt-4 rounded-2xl p-4 text-[13px]">
            <p className="font-bold">This attempt is {attempt.status}.</p>
            <p className="mt-1 text-[var(--cv-muted)]">
              Score: {attempt.score ?? "pending"} / {attempt.totalMarks ?? "-"} · Grading: {attempt.gradingStatus || "pending"}
            </p>
            <button type="button" onClick={() => { setAttempt(null); if (selected) open(selected.id) }}
              className="cv-secondary-btn mt-3 !px-3 !py-1.5 text-[12px]">View results</button>
          </div>
        )}

        {/* Result */}
        {result && (
          <article className="cv-panel mt-4 rounded-2xl p-4">
            <h2 className="text-[15px] font-black">Attempt result</h2>
            <div className="mt-2 flex flex-wrap gap-4 text-[13px]">
              <span>Score: <b>{result.score ?? "pending"}/{result.totalMarks}</b></span>
              <span>Percentage: <b>{result.percentage ?? 0}%</b></span>
              <span className={result.passed ? "text-emerald-700 dark:text-emerald-400" : "text-amber-300"}>
                {result.passed ? "Passed" : "Not passed"}
              </span>
              <span className="text-[var(--cv-muted)]">Grading: {result.gradingStatus || "pending"}</span>
            </div>
            {!result.resultsVisible && (
              <p className="mt-2 text-[12px] text-[var(--cv-muted)]">Detailed results are not released yet.</p>
            )}
            {result.resultsVisible && result.answers.length > 0 && (
              <ul className="mt-3 space-y-2">
                {result.answers.map((answer) => (
                  <li key={answer.questionId} className="rounded-xl border border-[var(--cv-border)] p-2.5 text-[12px]">
                    <div className="flex items-start justify-between gap-2">
                      <p className="font-medium">{answer.prompt}</p>
                      <span className="shrink-0 text-[var(--cv-muted)]">{answer.marksAwarded ?? "pending"}/{answer.marks}</span>
                    </div>
                    <p className="mt-1 text-[var(--cv-muted)]">
                      Your answer: {(answer.selectedOptions || []).join(", ") || answer.answerText || "Unanswered"}
                    </p>
                    {answer.correctAnswer?.length > 0 && (
                      <p className="mt-1 text-emerald-300">Correct answer: {answer.correctAnswer.join(", ")}</p>
                    )}
                    {answer.explanation && <p className="mt-1 text-[var(--cv-muted)]">{answer.explanation}</p>}
                    {answer.feedback && <p className="mt-1 text-emerald-300">Trainer feedback: {answer.feedback}</p>}
                  </li>
                ))}
              </ul>
            )}
            <button type="button" onClick={() => setResult(null)} className="cv-secondary-btn mt-3 !px-3 !py-1.5 text-[12px]">
              Close
            </button>
          </article>
        )}

        {/* Assessment detail */}
        {!attempt && selected && (
          <article className="cv-panel mt-4 rounded-2xl p-4">
            <div className="flex flex-wrap items-start justify-between gap-2">
              <h2 className="text-[18px] font-black">{selected.title}</h2>
              <div className="flex items-center gap-2 text-[11px]">
                <span className={`rounded-full px-2.5 py-0.5 font-bold ${AVAILABILITY_BADGE[selected.availability] || ""}`}>
                  {selected.availability}
                </span>
                <span className="text-[var(--cv-muted)]">{selected.totalMarks} marks · pass {selected.passingMarks}</span>
              </div>
            </div>
            <p className="mt-2 text-[13px] text-[var(--cv-muted)]">{selected.description}</p>
            {selected.instructions && <p className="mt-2 whitespace-pre-wrap text-[13px]">{selected.instructions}</p>}
            <div className="mt-2 flex flex-wrap gap-3 text-[11px] text-[var(--cv-muted)]">
              <span>⏱ {selected.durationMinutes} minutes</span>
              <span>🔁 Attempts {selected.attemptsUsed}/{selected.maxAttempts}</span>
              {selected.availableUntil && <span>📅 Closes {new Date(selected.availableUntil).toLocaleString()}</span>}
            </div>
            <div className="mt-3 flex flex-wrap gap-2">
              <button type="button" onClick={() => beginAttempt(selected.id)} disabled={!selected.canStart}
                className="cv-primary-btn !px-4 !py-2 text-sm disabled:cursor-not-allowed disabled:opacity-50">
                {selected.canStart ? "Start attempt" : "No attempts available"}
              </button>
              <button type="button" onClick={() => setSelected(null)} className="cv-secondary-btn !px-4 !py-2 text-sm">
                Back to list
              </button>
            </div>

            {history.length > 0 && (
              <div className="mt-4 border-t border-[var(--cv-border)] pt-3">
                <h3 className="text-[13px] font-black">Attempt history</h3>
                <ul className="mt-2 space-y-1.5 text-[12px]">
                  {history.map((entry) => (
                    <li key={entry.attemptId} className="flex flex-wrap items-center gap-2 rounded-lg border border-[var(--cv-border)] p-2">
                      <b>Attempt {entry.attemptNumber}</b>
                      <span className="text-[var(--cv-muted)]">{entry.status}</span>
                      <span className="ml-auto">{entry.score ?? "pending"}/{entry.totalMarks ?? "-"} · {entry.percentage ?? 0}%</span>
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </article>
        )}

        {/* Listing */}
        {!attempt && !selected && (
          loading ? <div className="mt-4"><SkeletonList count={3} /></div>
            : assessments.length === 0 ? (
              <div className="cv-panel mt-4">
                <EmptyState icon="🧠" title="No assessments yet"
                  description="Published assessments for your enrolled courses appear here." />
              </div>
            ) : (
              <ul className="mt-4 grid gap-3 sm:grid-cols-2">
                {assessments.map((assessment) => (
                  <li key={assessment.id}>
                    <button type="button" onClick={() => open(assessment.id)}
                      className="cv-panel h-full w-full rounded-2xl p-4 text-left transition hover:-translate-y-0.5 hover:border-emerald-400/40">
                      <div className="flex items-start justify-between gap-2">
                        <h2 className="text-[15px] font-bold">{assessment.title}</h2>
                        <span className={`rounded-full px-2.5 py-0.5 text-[10px] font-bold ${AVAILABILITY_BADGE[assessment.availability] || ""}`}>
                          {assessment.availability}
                        </span>
                      </div>
                      <p className="mt-1 line-clamp-2 text-[12px] text-[var(--cv-muted)]">{assessment.description}</p>
                      <div className="mt-2 flex flex-wrap gap-3 text-[11px] text-[var(--cv-muted)]">
                        <span>🎯 {assessment.totalMarks} marks</span>
                        <span>⏱ {assessment.durationMinutes} min</span>
                        <span>🔁 {assessment.attemptsUsed}/{assessment.maxAttempts}</span>
                        {assessment.lastAttemptStatus && <span>Last: {assessment.lastAttemptStatus}</span>}
                      </div>
                    </button>
                  </li>
                ))}
              </ul>
            )
        )}
      </section>

      <ConfirmModal
        open={confirmSubmit}
        title="Submit assessment?"
        message={`You answered ${answeredCount} of ${attempt?.questions.length ?? 0} questions. You cannot change answers after submitting.`}
        confirmLabel="Submit"
        danger={false}
        loading={saving}
        onConfirm={() => submit(false)}
        onCancel={() => (!saving ? setConfirmSubmit(false) : null)}
      />
    </main>
  )
}

export default StudentAssessments
