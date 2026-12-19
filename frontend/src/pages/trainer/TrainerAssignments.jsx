import { useCallback, useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import {
  archiveTrainerAssignment,
  createTrainerAssignment,
  listTrainerAssignments,
  publishTrainerAssignment,
  updateTrainerAssignment,
} from "../../api/assignmentApi"
import { getCurriculum } from "../../api/curriculumApi"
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

const EMPTY_FORM = {
  title: "", description: "", instructions: "", lessonId: "",
  maxMarks: 10, passingMarks: 5, startAt: "", dueAt: "", lateSubmissionAllowed: false,
  types: { TEXT: true, CODE: true, LINK: true }, resourceReferences: "", maxAttempts: 1,
}

function toLocalInput(value) {
  return value ? String(value).slice(0, 16) : ""
}

function formFrom(assignment) {
  const types = { TEXT: false, CODE: false, LINK: false }
  for (const type of (assignment.allowedSubmissionTypes || "").split(",")) {
    if (type.trim() in types) types[type.trim()] = true
  }
  return {
    title: assignment.title || "", description: assignment.description || "",
    instructions: assignment.instructions || "", lessonId: assignment.lessonId ?? "",
    maxMarks: assignment.maxMarks ?? 10, passingMarks: assignment.passingMarks ?? 5,
    startAt: toLocalInput(assignment.startAt), dueAt: toLocalInput(assignment.dueAt),
    lateSubmissionAllowed: Boolean(assignment.lateSubmissionAllowed),
    types: types.TEXT || types.CODE || types.LINK ? types : { TEXT: true, CODE: true, LINK: true },
    resourceReferences: assignment.resourceReferences || "", maxAttempts: assignment.maxAttempts ?? 1,
  }
}

function TrainerAssignments() {
  const { slug } = useParams()
  const { showToast } = useToast()
  const [assignments, setAssignments] = useState([])
  const [lessons, setLessons] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [editor, setEditor] = useState(null) // { id?, form }
  const [working, setWorking] = useState(false)
  const [pending, setPending] = useState(null) // { action, assignment }

  const load = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listTrainerAssignments(slug)
      setAssignments(response.data || [])
    } catch (err) {
      setError(err.response?.data?.message || "Could not load assignments.")
    } finally {
      setLoading(false)
    }
  }, [slug])

  useEffect(() => {
    load()
    getCurriculum(slug)
      .then((response) => setLessons((response.data?.modules || []).flatMap((module) => module.lessons || [])))
      .catch(() => setLessons([]))
  }, [load, slug])

  const update = (name, value) =>
    setEditor((previous) => ({ ...previous, form: { ...previous.form, [name]: value } }))

  const save = async (event) => {
    event.preventDefault()
    if (!editor) return
    const form = editor.form
    if (!form.title.trim() || !form.description.trim()) {
      setError("Title and description are required.")
      return
    }
    const allowed = Object.entries(form.types).filter(([, enabled]) => enabled).map(([type]) => type)
    if (!allowed.length) {
      setError("Select at least one submission type.")
      return
    }
    const payload = {
      title: form.title.trim(),
      description: form.description.trim(),
      instructions: form.instructions,
      lessonId: form.lessonId === "" ? null : Number(form.lessonId),
      maxMarks: Number(form.maxMarks),
      passingMarks: Number(form.passingMarks),
      startAt: form.startAt || null,
      dueAt: form.dueAt || null,
      lateSubmissionAllowed: form.lateSubmissionAllowed,
      allowedSubmissionTypes: allowed.join(","),
      resourceReferences: form.resourceReferences,
      maxAttempts: Number(form.maxAttempts),
    }
    setWorking(true)
    setError("")
    try {
      if (editor.id) await updateTrainerAssignment(slug, editor.id, payload)
      else await createTrainerAssignment(slug, payload)
      showToast?.(editor.id ? "Assignment updated." : "Assignment created.", "success")
      setEditor(null)
      await load()
    } catch (err) {
      setError(err.response?.data?.message || "Could not save the assignment.")
    } finally {
      setWorking(false)
    }
  }

  const runPending = async () => {
    if (!pending) return
    setWorking(true)
    try {
      if (pending.action === "publish") await publishTrainerAssignment(slug, pending.assignment.id, true)
      if (pending.action === "unpublish") await publishTrainerAssignment(slug, pending.assignment.id, false)
      if (pending.action === "archive") await archiveTrainerAssignment(slug, pending.assignment.id)
      showToast?.("Assignment updated.", "success")
      setPending(null)
      await load()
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
              Course <span className="cv-gradient-text">assignments.</span>
            </h1>
            <p className="mt-1 font-mono text-[12px] text-[var(--cv-muted)]">{slug}</p>
          </div>
          <button
            type="button"
            onClick={() => setEditor({ id: null, form: { ...EMPTY_FORM } })}
            className="cv-primary-btn !px-4 !py-2.5 text-sm"
          >
            + Create assignment
          </button>
        </div>

        {error && (
          <div role="alert" className="mt-3 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        {editor && (
          <form onSubmit={save} className="cv-panel mt-4 space-y-3 rounded-2xl p-4" noValidate>
            <p className="text-[13px] font-bold text-emerald-300">
              {editor.id ? "Edit assignment" : "New assignment"}
            </p>
            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className={LABEL} htmlFor="assignment-title">Title *</label>
                <input id="assignment-title" className="cv-input !py-2 text-sm" value={editor.form.title}
                  onChange={(event) => update("title", event.target.value)} required />
              </div>
              <div>
                <label className={LABEL} htmlFor="assignment-lesson">Lesson (optional)</label>
                <select id="assignment-lesson" className="cv-input !py-2 text-sm" value={editor.form.lessonId}
                  onChange={(event) => update("lessonId", event.target.value)}>
                  <option value="">No specific lesson</option>
                  {lessons.map((lesson) => (
                    <option key={lesson.id} value={lesson.id}>{lesson.title}</option>
                  ))}
                </select>
              </div>
            </div>
            <div>
              <label className={LABEL} htmlFor="assignment-description">Description *</label>
              <textarea id="assignment-description" rows={2} className="cv-input !py-2 text-sm"
                value={editor.form.description} onChange={(event) => update("description", event.target.value)} required />
            </div>
            <div>
              <label className={LABEL} htmlFor="assignment-instructions">Instructions</label>
              <textarea id="assignment-instructions" rows={3} className="cv-input !py-2 text-sm"
                value={editor.form.instructions} onChange={(event) => update("instructions", event.target.value)} />
            </div>
            <div className="grid gap-3 sm:grid-cols-4">
              <div>
                <label className={LABEL} htmlFor="assignment-max">Max marks *</label>
                <input id="assignment-max" type="number" min="1" className="cv-input !py-2 text-sm"
                  value={editor.form.maxMarks} onChange={(event) => update("maxMarks", event.target.value)} />
              </div>
              <div>
                <label className={LABEL} htmlFor="assignment-passing">Passing marks *</label>
                <input id="assignment-passing" type="number" min="0" className="cv-input !py-2 text-sm"
                  value={editor.form.passingMarks} onChange={(event) => update("passingMarks", event.target.value)} />
              </div>
              <div>
                <label className={LABEL} htmlFor="assignment-attempts">Max attempts</label>
                <input id="assignment-attempts" type="number" min="1" className="cv-input !py-2 text-sm"
                  value={editor.form.maxAttempts} onChange={(event) => update("maxAttempts", event.target.value)} />
              </div>
              <div>
                <label className={LABEL} htmlFor="assignment-resources">Resource references</label>
                <input id="assignment-resources" className="cv-input !py-2 text-sm"
                  value={editor.form.resourceReferences} onChange={(event) => update("resourceReferences", event.target.value)} />
              </div>
            </div>
            <div className="grid gap-3 sm:grid-cols-2">
              <div>
                <label className={LABEL} htmlFor="assignment-start">Start date</label>
                <input id="assignment-start" type="datetime-local" className="cv-input !py-2 text-sm"
                  value={editor.form.startAt} onChange={(event) => update("startAt", event.target.value)} />
              </div>
              <div>
                <label className={LABEL} htmlFor="assignment-due">Due date</label>
                <input id="assignment-due" type="datetime-local" className="cv-input !py-2 text-sm"
                  value={editor.form.dueAt} onChange={(event) => update("dueAt", event.target.value)} />
              </div>
            </div>
            <fieldset className="flex flex-wrap gap-4 text-[13px] text-[var(--cv-muted)]">
              <legend className="mb-1 text-[12px] font-medium">Allowed submission types</legend>
              {["TEXT", "CODE", "LINK"].map((type) => (
                <label key={type} className="flex items-center gap-2">
                  <input type="checkbox" className="cv-check" checked={editor.form.types[type]}
                    onChange={(event) => setEditor((previous) => ({
                      ...previous,
                      form: { ...previous.form, types: { ...previous.form.types, [type]: event.target.checked } },
                    }))} />
                  {type}
                </label>
              ))}
              <label className="flex items-center gap-2">
                <input type="checkbox" className="cv-check" checked={editor.form.lateSubmissionAllowed}
                  onChange={(event) => update("lateSubmissionAllowed", event.target.checked)} />
                Allow late submissions
              </label>
            </fieldset>
            <div className="flex gap-2">
              <button type="submit" disabled={working} className="cv-primary-btn !px-4 !py-2 text-sm disabled:opacity-60">
                {working ? "Saving…" : editor.id ? "Save changes" : "Create assignment"}
              </button>
              <button type="button" onClick={() => setEditor(null)} className="cv-secondary-btn !px-4 !py-2 text-sm">
                Cancel
              </button>
            </div>
          </form>
        )}

        <div className="mt-4">
          {loading ? (
            <SkeletonTable rows={4} columns={4} />
          ) : assignments.length === 0 ? (
            <div className="cv-panel">
              <EmptyState icon="📝" title="No assignments yet"
                description="Create an assignment for your students, then publish it when it is ready." />
            </div>
          ) : (
            <ul className="grid gap-3 lg:grid-cols-2">
              {assignments.map((assignment) => (
                <li key={assignment.id} className="cv-panel rounded-2xl p-4">
                  <div className="flex items-start justify-between gap-2">
                    <h2 className="text-[15px] font-bold">{assignment.title}</h2>
                    <span className={`rounded-full border px-2.5 py-0.5 text-[10px] font-bold ${STATUS_STYLES[assignment.status] || ""}`}>
                      {assignment.status}
                    </span>
                  </div>
                  <p className="mt-1 text-[12px] text-[var(--cv-muted)]">{assignment.description}</p>
                  <div className="mt-2 flex flex-wrap gap-3 text-[11px] text-[var(--cv-muted)]">
                    <span>🎯 {assignment.maxMarks} marks (pass {assignment.passingMarks})</span>
                    <span>📥 {assignment.submissionCount} submissions</span>
                    <span>✅ {assignment.gradedCount} graded</span>
                    <span>⏳ {assignment.pendingCount} pending</span>
                    {assignment.dueAt && <span>📅 Due {new Date(assignment.dueAt).toLocaleString()}</span>}
                  </div>
                  <div className="mt-3 flex flex-wrap items-center gap-3 border-t border-[var(--cv-border)] pt-3 text-[12px]">
                    <button type="button" onClick={() => setEditor({ id: assignment.id, form: formFrom(assignment) })}
                      className="font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-lime-300">
                      Edit
                    </button>
                    {assignment.status === "PUBLISHED" ? (
                      <button type="button" onClick={() => setPending({ action: "unpublish", assignment })}
                        className="text-[var(--cv-muted)] hover:text-[var(--cv-text)]">Unpublish</button>
                    ) : assignment.status === "DRAFT" ? (
                      <button type="button" onClick={() => setPending({ action: "publish", assignment })}
                        className="text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-emerald-300">Publish</button>
                    ) : null}
                    {assignment.status !== "ARCHIVED" && (
                      <button type="button" onClick={() => setPending({ action: "archive", assignment })}
                        className="text-[var(--cv-muted)] hover:text-[var(--cv-text)]">Archive</button>
                    )}
                    <Link to={`/trainer/courses/${slug}/assignments/${assignment.id}/submissions`}
                      className="ml-auto font-bold text-emerald-700 dark:text-lime-300 hover:text-emerald-800 dark:hover:text-emerald-300">
                      Submissions
                    </Link>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </div>
      </section>

      <ConfirmModal
        open={Boolean(pending)}
        title={pending?.action === "archive" ? "Archive assignment?" : pending?.action === "publish" ? "Publish assignment?" : "Unpublish assignment?"}
        message={pending?.action === "archive"
          ? "The assignment is archived and hidden from students. Submissions and grading history are preserved."
          : pending?.action === "publish"
            ? "Enrolled students are notified and can start submitting."
            : "Students will no longer see this assignment."}
        confirmLabel={pending?.action === "archive" ? "Archive" : pending?.action === "publish" ? "Publish" : "Unpublish"}
        danger={pending?.action !== "publish"}
        loading={working}
        onConfirm={runPending}
        onCancel={() => (!working ? setPending(null) : null)}
      />
    </main>
  )
}

export default TrainerAssignments
