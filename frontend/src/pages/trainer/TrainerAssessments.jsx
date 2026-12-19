import { useCallback, useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import {
  addAssessmentQuestion,
  archiveTrainerAssessment,
  createTrainerAssessment,
  deleteAssessmentQuestion,
  getAssessmentResults,
  listAssessmentQuestions,
  listTrainerAssessments,
  publishTrainerAssessment,
} from "../../api/assessmentApi"
import ConfirmModal from "../../components/common/ConfirmModal"
import EmptyState from "../../components/common/EmptyState"
import { SkeletonTable } from "../../components/common/Skeleton"
import { useToast } from "../../context/ToastContext"

const LABEL = "mb-1 block text-[12px] font-medium text-[var(--cv-muted)]"
const STATUS_STYLES = {
  DRAFT: "bg-amber-400/15 text-amber-300 border-amber-400/30",
  PUBLISHED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300 border-emerald-400/30",
  ARCHIVED: "bg-slate-400/15 text-slate-300 border-slate-400/30",
}
const QUESTION_TYPES = ["SINGLE_CHOICE", "MULTIPLE_SELECT", "TRUE_FALSE", "SHORT_ANSWER", "FILL_BLANK"]

const EMPTY_ASSESSMENT = {
  title: "", description: "", instructions: "", durationMinutes: 20,
  passingMarks: 5, maxAttempts: 1, resultVisibility: "AFTER_SUBMISSION", randomizeQuestions: false,
}
const EMPTY_QUESTION = {
  type: "SINGLE_CHOICE", prompt: "", optionsText: "", answerText: "", marks: 1, negativeMarks: 0, explanation: "",
}

function linesToList(text) {
  return text.split("\n").map((line) => line.trim()).filter(Boolean)
}

function TrainerAssessments() {
  const { slug } = useParams()
  const { showToast } = useToast()
  const [assessments, setAssessments] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [form, setForm] = useState(null)
  const [selected, setSelected] = useState(null)
  const [questions, setQuestions] = useState([])
  const [results, setResults] = useState(null)
  const [questionForm, setQuestionForm] = useState(null)
  const [working, setWorking] = useState(false)
  const [pending, setPending] = useState(null) // { action: "publish"|"archive"|"deleteQuestion", ... }

  const load = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listTrainerAssessments(slug)
      setAssessments(response.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load assessments.")
    } finally {
      setLoading(false)
    }
  }, [slug])

  useEffect(() => { load() }, [load])

  const openAssessment = async (assessment) => {
    setSelected(assessment)
    setResults(null)
    setQuestionForm(null)
    try {
      const [questionResponse, resultResponse] = await Promise.all([
        listAssessmentQuestions(slug, assessment.id),
        getAssessmentResults(slug, assessment.id),
      ])
      setQuestions(questionResponse.data || [])
      setResults(resultResponse.data)
    } catch (err) {
      setError(err.response?.data?.message || "Could not load the assessment.")
    }
  }

  const saveAssessment = async (event) => {
    event.preventDefault()
    setWorking(true)
    setError("")
    try {
      await createTrainerAssessment(slug, {
        ...form,
        durationMinutes: Number(form.durationMinutes),
        passingMarks: Number(form.passingMarks),
        maxAttempts: Number(form.maxAttempts),
      })
      showToast?.("Assessment created.", "success")
      setForm(null)
      await load()
    } catch (err) {
      setError(err.response?.data?.message || "Could not create the assessment.")
    } finally {
      setWorking(false)
    }
  }

  const saveQuestion = async (event) => {
    event.preventDefault()
    if (!selected || !questionForm) return
    setWorking(true)
    setError("")
    try {
      await addAssessmentQuestion(slug, selected.id, {
        type: questionForm.type,
        prompt: questionForm.prompt,
        options: questionForm.type === "TRUE_FALSE" ? ["True", "False"] : linesToList(questionForm.optionsText),
        correctAnswer: questionForm.type === "SHORT_ANSWER"
          ? []
          : linesToList(questionForm.answerText),
        marks: Number(questionForm.marks),
        negativeMarks: Number(questionForm.negativeMarks),
        explanation: questionForm.explanation,
      })
      showToast?.("Question added.", "success")
      setQuestionForm(null)
      await openAssessment(selected)
    } catch (err) {
      setError(err.response?.data?.message || "Could not add the question.")
    } finally {
      setWorking(false)
    }
  }

  const runPending = async () => {
    if (!pending) return
    setWorking(true)
    setError("")
    try {
      if (pending.action === "publish") await publishTrainerAssessment(slug, selected.id, true)
      if (pending.action === "unpublish") await publishTrainerAssessment(slug, selected.id, false)
      if (pending.action === "archive") await archiveTrainerAssessment(slug, selected.id)
      if (pending.action === "deleteQuestion") await deleteAssessmentQuestion(slug, selected.id, pending.questionId)
      showToast?.("Assessment updated.", "success")
      setPending(null)
      await load()
      if (selected) await openAssessment(pending.assessment || selected)
    } catch (err) {
      setError(err.response?.data?.message || "The action failed.")
    } finally {
      setWorking(false)
    }
  }

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-6xl px-4 py-8">
        <Link to="/trainer/courses" className="text-[12px] text-[var(--cv-muted)] hover:text-emerald-800 dark:hover:text-emerald-300">
          ← Back to courses
        </Link>
        <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
          <div>
            <p className="cv-kicker">TRAINER WORKSPACE</p>
            <h1 className="mt-1 text-[26px] font-black tracking-tight">
              Course <span className="cv-gradient-text">assessments.</span>
            </h1>
            <p className="mt-1 font-mono text-[12px] text-[var(--cv-muted)]">{slug}</p>
          </div>
          <button type="button" onClick={() => setForm({ ...EMPTY_ASSESSMENT })}
            className="cv-primary-btn !px-4 !py-2.5 text-sm">+ Create assessment</button>
        </div>

        {error && (
          <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        {form && (
          <form onSubmit={saveAssessment} className="cv-panel mt-4 space-y-3 rounded-2xl p-4" noValidate>
            <p className="text-[13px] font-bold text-emerald-300">New assessment</p>
            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className={LABEL} htmlFor="assessment-title">Title *</label>
                <input id="assessment-title" className="cv-input !py-2 text-sm" value={form.title}
                  onChange={(event) => setForm({ ...form, title: event.target.value })} required />
              </div>
              <div>
                <label className={LABEL} htmlFor="assessment-duration">Duration (minutes) *</label>
                <input id="assessment-duration" type="number" min="1" className="cv-input !py-2 text-sm"
                  value={form.durationMinutes}
                  onChange={(event) => setForm({ ...form, durationMinutes: event.target.value })} />
              </div>
            </div>
            <div>
              <label className={LABEL} htmlFor="assessment-description">Description *</label>
              <textarea id="assessment-description" rows={2} className="cv-input !py-2 text-sm" value={form.description}
                onChange={(event) => setForm({ ...form, description: event.target.value })} required />
            </div>
            <div>
              <label className={LABEL} htmlFor="assessment-instructions">Instructions</label>
              <textarea id="assessment-instructions" rows={2} className="cv-input !py-2 text-sm"
                value={form.instructions}
                onChange={(event) => setForm({ ...form, instructions: event.target.value })} />
            </div>
            <div className="grid gap-3 sm:grid-cols-4">
              <div>
                <label className={LABEL} htmlFor="assessment-passing">Passing marks *</label>
                <input id="assessment-passing" type="number" min="0" className="cv-input !py-2 text-sm"
                  value={form.passingMarks}
                  onChange={(event) => setForm({ ...form, passingMarks: event.target.value })} />
              </div>
              <div>
                <label className={LABEL} htmlFor="assessment-attempts">Max attempts</label>
                <input id="assessment-attempts" type="number" min="1" className="cv-input !py-2 text-sm"
                  value={form.maxAttempts}
                  onChange={(event) => setForm({ ...form, maxAttempts: event.target.value })} />
              </div>
              <div>
                <label className={LABEL} htmlFor="assessment-visibility">Result visibility</label>
                <select id="assessment-visibility" className="cv-input !py-2 text-sm" value={form.resultVisibility}
                  onChange={(event) => setForm({ ...form, resultVisibility: event.target.value })}>
                  {["IMMEDIATE", "AFTER_SUBMISSION", "AFTER_DUE", "MANUAL", "NEVER"].map((value) => (
                    <option key={value} value={value}>{value}</option>
                  ))}
                </select>
              </div>
              <label className="flex items-end gap-2 pb-2 text-[12px] text-[var(--cv-muted)]">
                <input type="checkbox" className="cv-check" checked={form.randomizeQuestions}
                  onChange={(event) => setForm({ ...form, randomizeQuestions: event.target.checked })} />
                Randomize questions
              </label>
            </div>
            <div className="flex gap-2">
              <button type="submit" disabled={working} className="cv-primary-btn !px-4 !py-2 text-sm disabled:opacity-60">
                {working ? "Saving…" : "Create assessment"}
              </button>
              <button type="button" onClick={() => setForm(null)} className="cv-secondary-btn !px-4 !py-2 text-sm">Cancel</button>
            </div>
          </form>
        )}

        <div className="mt-4 grid gap-4 lg:grid-cols-[320px_1fr]">
          <div className="cv-panel rounded-2xl p-4">
            <h2 className="text-[14px] font-black">Assessments</h2>
            {loading ? (
              <p className="mt-2 text-[12px] text-[var(--cv-muted)]">Loading…</p>
            ) : assessments.length === 0 ? (
              <p className="mt-2 text-[12px] text-[var(--cv-muted)]">No assessments yet.</p>
            ) : (
              <ul className="mt-2 space-y-2">
                {assessments.map((assessment) => (
                  <li key={assessment.id}>
                    <button type="button" onClick={() => openAssessment(assessment)}
                      className={`w-full rounded-xl border p-2.5 text-left transition ${
                        selected?.id === assessment.id
                          ? "border-emerald-500/60 bg-emerald-500/10"
                          : "border-[var(--cv-border)] hover:border-emerald-400/40"
                      }`}>
                      <span className="flex items-center justify-between gap-2">
                        <span className="text-[13px] font-bold">{assessment.title}</span>
                        <span className={`rounded-full border px-2 py-0.5 text-[9px] font-bold ${STATUS_STYLES[assessment.status] || ""}`}>
                          {assessment.status}
                        </span>
                      </span>
                      <span className="mt-1 block text-[11px] text-[var(--cv-muted)]">
                        {assessment.questionCount} questions · {assessment.totalMarks} marks · {assessment.attemptCount} attempts
                      </span>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>

          <div className="cv-panel min-w-0 rounded-2xl p-4">
            {!selected ? (
              <EmptyState icon="🧠" title="Select an assessment"
                description="Open an assessment to build questions and review results." />
            ) : (
              <>
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h2 className="text-[15px] font-black">{selected.title}</h2>
                    <p className="text-[11px] text-[var(--cv-muted)]">
                      {selected.durationMinutes} min · pass {selected.passingMarks}/{selected.totalMarks} · {selected.maxAttempts} attempt(s)
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-3 text-[12px]">
                    {selected.status === "PUBLISHED" ? (
                      <button type="button" onClick={() => setPending({ action: "unpublish", assessment: selected })}
                        className="text-[var(--cv-muted)] hover:text-[var(--cv-text)]">Unpublish</button>
                    ) : selected.status === "DRAFT" ? (
                      <button type="button" onClick={() => setPending({ action: "publish", assessment: selected })}
                        className="text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-emerald-300">Publish</button>
                    ) : null}
                    {selected.status !== "ARCHIVED" && (
                      <button type="button" onClick={() => setPending({ action: "archive", assessment: selected })}
                        className="text-red-400 hover:text-red-300">Archive</button>
                    )}
                  </div>
                </div>

                {results && (
                  <div className="mt-3 flex flex-wrap gap-3 rounded-xl border border-[var(--cv-border)] p-2.5 text-[11px] text-[var(--cv-muted)]">
                    <span>Attempts: {results.totalAttempts}</span>
                    <span>Submitted: {results.submittedAttempts}</span>
                    <span>Avg score: {results.averageScore}</span>
                    <span>Pass: {results.passPercentage}%</span>
                    <span>High: {results.highestScore}</span>
                    <span>Low: {results.lowestScore}</span>
                  </div>
                )}

                <div className="mt-3 flex items-center justify-between">
                  <h3 className="text-[13px] font-black">Questions ({questions.length})</h3>
                  <button type="button" onClick={() => setQuestionForm({ ...EMPTY_QUESTION })}
                    className="cv-secondary-btn !px-3 !py-1.5 text-[12px]">+ Add question</button>
                </div>

                {questions.length === 0 ? (
                  <p className="mt-2 text-[12px] text-[var(--cv-muted)]">No questions yet.</p>
                ) : (
                  <ol className="mt-2 space-y-2">
                    {questions.map((question, index) => (
                      <li key={question.id} className="rounded-xl border border-[var(--cv-border)] p-2.5">
                        <div className="flex items-start justify-between gap-2">
                          <p className="text-[13px]">
                            <span className="text-[var(--cv-muted)]">{index + 1}. </span>
                            {question.prompt}
                          </p>
                          <button type="button"
                            onClick={() => setPending({ action: "deleteQuestion", questionId: question.id, assessment: selected })}
                            aria-label={`Delete question ${index + 1}`}
                            className="text-[11px] text-red-400 hover:text-red-300">Delete</button>
                        </div>
                        <p className="mt-1 text-[11px] text-[var(--cv-muted)]">
                          {question.type} · {question.marks} mark(s) · key: {(question.correctAnswer || []).join(", ") || "manual"}
                        </p>
                      </li>
                    ))}
                  </ol>
                )}

                {questionForm && (
                  <form onSubmit={saveQuestion} className="mt-3 space-y-2 rounded-xl border border-emerald-500/40 bg-emerald-500/5 p-3" noValidate>
                    <div className="grid gap-2 sm:grid-cols-3">
                      <div>
                        <label className={LABEL} htmlFor="question-type">Type</label>
                        <select id="question-type" className="cv-input !py-2 text-sm" value={questionForm.type}
                          onChange={(event) => setQuestionForm({ ...questionForm, type: event.target.value })}>
                          {QUESTION_TYPES.map((type) => <option key={type} value={type}>{type}</option>)}
                        </select>
                      </div>
                      <div>
                        <label className={LABEL} htmlFor="question-marks">Marks</label>
                        <input id="question-marks" type="number" min="1" className="cv-input !py-2 text-sm"
                          value={questionForm.marks}
                          onChange={(event) => setQuestionForm({ ...questionForm, marks: event.target.value })} />
                      </div>
                      <div>
                        <label className={LABEL} htmlFor="question-negative">Negative marks</label>
                        <input id="question-negative" type="number" min="0" className="cv-input !py-2 text-sm"
                          value={questionForm.negativeMarks}
                          onChange={(event) => setQuestionForm({ ...questionForm, negativeMarks: event.target.value })} />
                      </div>
                    </div>
                    <div>
                      <label className={LABEL} htmlFor="question-prompt">Question *</label>
                      <textarea id="question-prompt" rows={2} className="cv-input !py-2 text-sm" value={questionForm.prompt}
                        onChange={(event) => setQuestionForm({ ...questionForm, prompt: event.target.value })} required />
                    </div>
                    {questionForm.type !== "TRUE_FALSE" && questionForm.type !== "SHORT_ANSWER" && (
                      <div>
                        <label className={LABEL} htmlFor="question-options">
                          Options (one per line){questionForm.type === "FILL_BLANK" ? " — not used for fill-in-the-blank" : ""}
                        </label>
                        <textarea id="question-options" rows={3} className="cv-input !py-2 text-sm"
                          value={questionForm.optionsText}
                          onChange={(event) => setQuestionForm({ ...questionForm, optionsText: event.target.value })} />
                      </div>
                    )}
                    {questionForm.type !== "SHORT_ANSWER" && (
                      <div>
                        <label className={LABEL} htmlFor="question-answer">
                          {questionForm.type === "FILL_BLANK" ? "Accepted answers (one per line)" : "Correct answer(s) (one per line)"}
                        </label>
                        <textarea id="question-answer" rows={2} className="cv-input !py-2 text-sm"
                          value={questionForm.answerText}
                          onChange={(event) => setQuestionForm({ ...questionForm, answerText: event.target.value })} />
                      </div>
                    )}
                    <div>
                      <label className={LABEL} htmlFor="question-explanation">Explanation</label>
                      <input id="question-explanation" className="cv-input !py-2 text-sm"
                        value={questionForm.explanation}
                        onChange={(event) => setQuestionForm({ ...questionForm, explanation: event.target.value })} />
                    </div>
                    <div className="flex gap-2">
                      <button type="submit" disabled={working} className="cv-primary-btn !px-4 !py-2 text-sm disabled:opacity-60">
                        {working ? "Saving…" : "Add question"}
                      </button>
                      <button type="button" onClick={() => setQuestionForm(null)} className="cv-secondary-btn !px-4 !py-2 text-sm">Cancel</button>
                    </div>
                  </form>
                )}
              </>
            )}
          </div>
        </div>
      </section>

      <ConfirmModal
        open={Boolean(pending)}
        title={pending?.action === "deleteQuestion" ? "Delete question?"
          : pending?.action === "archive" ? "Archive assessment?"
            : pending?.action === "publish" ? "Publish assessment?" : "Unpublish assessment?"}
        message={pending?.action === "deleteQuestion"
          ? "The question is removed from this assessment. Assessments with attempts cannot be changed."
          : pending?.action === "archive"
            ? "Archived assessments are hidden from students; attempts and scores are preserved."
            : "Students see this change immediately."}
        confirmLabel={pending?.action === "deleteQuestion" ? "Delete" : pending?.action === "publish" ? "Publish" : pending?.action === "archive" ? "Archive" : "Unpublish"}
        danger={pending?.action !== "publish"}
        loading={working}
        onConfirm={runPending}
        onCancel={() => (!working ? setPending(null) : null)}
      />
    </main>
  )
}

export default TrainerAssessments
