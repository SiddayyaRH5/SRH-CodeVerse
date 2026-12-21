import { useCallback, useEffect, useMemo, useState } from "react"
import { Link, useParams } from "react-router-dom"
import {
  createLesson,
  createModule,
  deleteLesson,
  deleteModule,
  getCurriculum,
  reorderCurriculum,
  updateLesson,
  updateLessonVideo,
  updateModule,
} from "../../api/curriculumApi"
import ConfirmModal from "../../components/common/ConfirmModal"
import EmptyState from "../../components/common/EmptyState"
import { SkeletonTable } from "../../components/common/Skeleton"
import VideoEmbedPreview from "../../components/management/VideoEmbedPreview"
import { useToast } from "../../context/ToastContext"

const LABEL = "mb-1 block text-[12px] font-medium text-[var(--cv-muted)]"

const EMPTY_LESSON = {
  title: "",
  description: "",
  lessonContent: "",
  videoUrl: "",
  codeExample: "",
  exercise: "",
  quiz: "",
  learningObjectives: "",
  commonMistakes: "",
  expectedOutput: "",
  resources: "",
  estimatedMinutes: "",
}

const LESSON_CONTENT_FIELDS = [
  { name: "lessonContent", label: "Lesson content", textarea: true },
  { name: "videoUrl", label: "Video URL" },
  { name: "codeExample", label: "Code example", textarea: true },
  { name: "exercise", label: "Exercise", textarea: true },
  { name: "quiz", label: "Quiz (existing quiz format)", textarea: true },
  { name: "learningObjectives", label: "Learning objectives", textarea: true },
  { name: "commonMistakes", label: "Common mistakes", textarea: true },
  { name: "expectedOutput", label: "Expected output", textarea: true },
  { name: "resources", label: "Resources", textarea: true },
]

const STATUS_STYLES = {
  DRAFT: "bg-amber-400/15 text-amber-300 border-amber-400/30",
  PUBLISHED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300 border-emerald-400/30",
  ARCHIVED: "bg-slate-400/15 text-slate-300 border-slate-400/30",
}

const TYPE_STYLES = {
  VIDEO: "bg-lime-500/15 text-lime-800 dark:text-lime-300",
  CODING: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300",
  TEXT: "bg-slate-400/15 text-slate-300",
}

function buildReorderPayload(modules) {
  return {
    moduleIds: modules.map((module) => module.id),
    lessons: modules.map((module) => ({
      moduleId: module.id,
      lessonIds: module.lessons.map((lesson) => lesson.id),
    })),
  }
}

function CurriculumBuilder() {
  const { slug } = useParams()
  const { showToast } = useToast()

  const [curriculum, setCurriculum] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [saveState, setSaveState] = useState("idle") // idle | saving | saved
  const [selectedModuleId, setSelectedModuleId] = useState(null)
  const [moduleDraft, setModuleDraft] = useState(null) // { mode: "create" | "edit", title, description }
  const [lessonEditor, setLessonEditor] = useState(null) // { mode: "create" | "edit", lessonId, moduleId, form }
  const [pendingDelete, setPendingDelete] = useState(null) // { type: "module" | "lesson", id, title }
  const [working, setWorking] = useState(false)
  const [dragModuleIdx, setDragModuleIdx] = useState(null)
  const [dragLessonIdx, setDragLessonIdx] = useState(null)

  const load = useCallback(async (options = {}) => {
    if (!options.silent) setLoading(true)
    setError("")
    try {
      const response = await getCurriculum(slug)
      const data = response.data
      setCurriculum(data)
      setSelectedModuleId((current) => {
        if (current && data.modules.some((module) => module.id === current)) return current
        return data.modules[0]?.id ?? null
      })
      if (!options.silent) setSaveState("idle")
    } catch (err) {
      setError(err.response?.data?.message || "Could not load the curriculum.")
    } finally {
      setLoading(false)
    }
  }, [slug])

  useEffect(() => {
    load()
  }, [load])

  const modules = curriculum?.modules ?? []
  const selectedModule = useMemo(
    () => modules.find((module) => module.id === selectedModuleId) ?? null,
    [modules, selectedModuleId]
  )
  const totalLessons = curriculum?.totalLessons ?? 0

  const runMutation = async (action, successMessage) => {
    setWorking(true)
    setSaveState("saving")
    setError("")
    try {
      await action()
      setSaveState("saved")
      showToast?.(successMessage, "success")
      await load({ silent: true })
      return true
    } catch (err) {
      setSaveState("idle")
      const message = err.response?.data?.message || "The operation failed."
      setError(message)
      showToast?.(message, "error")
      return false
    } finally {
      setWorking(false)
    }
  }

  const applyReorder = (nextModules, successMessage) =>
    runMutation(() => reorderCurriculum(slug, buildReorderPayload(nextModules)), successMessage)

  const moveModule = (index, direction) => {
    const target = index + direction
    if (target < 0 || target >= modules.length) return
    const next = [...modules]
    ;[next[index], next[target]] = [next[target], next[index]]
    applyReorder(next, "Module reordered.")
  }

  const moveLesson = (module, lessonIndex, direction) => {
    const target = lessonIndex + direction
    if (target < 0 || target >= module.lessons.length) return
    const next = modules.map((candidate) => {
      if (candidate.id !== module.id) return candidate
      const lessons = [...candidate.lessons]
      ;[lessons[lessonIndex], lessons[target]] = [lessons[target], lessons[lessonIndex]]
      return { ...candidate, lessons }
    })
    applyReorder(next, "Lesson reordered.")
  }

  const dropModule = (targetIdx) => {
    if (dragModuleIdx === null || dragModuleIdx === targetIdx) {
      setDragModuleIdx(null)
      return
    }
    const next = [...modules]
    const [moved] = next.splice(dragModuleIdx, 1)
    next.splice(targetIdx, 0, moved)
    setDragModuleIdx(null)
    applyReorder(next, "Module reordered.")
  }

  const dropLesson = (module, targetIdx) => {
    if (dragLessonIdx === null || dragLessonIdx === targetIdx) {
      setDragLessonIdx(null)
      return
    }
    const next = modules.map((candidate) => {
      if (candidate.id !== module.id) return candidate
      const lessons = [...candidate.lessons]
      const [moved] = lessons.splice(dragLessonIdx, 1)
      lessons.splice(targetIdx, 0, moved)
      return { ...candidate, lessons }
    })
    setDragLessonIdx(null)
    applyReorder(next, "Lesson reordered.")
  }

  const moveLessonToModule = (fromModule, lessonId, toModuleId) => {
    if (!toModuleId || Number(toModuleId) === fromModule.id) return
    const next = modules.map((module) => {
      if (module.id === fromModule.id) {
        return { ...module, lessons: module.lessons.filter((lesson) => lesson.id !== lessonId) }
      }
      if (module.id === Number(toModuleId)) {
        const lesson = fromModule.lessons.find((candidate) => candidate.id === lessonId)
        return { ...module, lessons: [...module.lessons, lesson] }
      }
      return module
    })
    applyReorder(next, "Lesson moved.")
  }

  const saveModule = () => {
    const title = moduleDraft?.title?.trim()
    if (!title) {
      setError("Module title is required.")
      return
    }
    const payload = { title, description: moduleDraft.description }
    const action = moduleDraft.mode === "edit"
      ? () => updateModule(slug, moduleDraft.id, payload)
      : () => createModule(slug, payload)
    runMutation(action, moduleDraft.mode === "edit" ? "Module updated." : "Module created.")
      .then((ok) => { if (ok) setModuleDraft(null) })
  }

  const saveLesson = () => {
    const form = lessonEditor?.form
    if (!form?.title?.trim() || !form?.description?.trim()) {
      setError("Lesson title and description are required.")
      return
    }
    const payload = {
      ...form,
      moduleId: lessonEditor.moduleId,
      estimatedMinutes: form.estimatedMinutes === "" ? null : Number(form.estimatedMinutes),
    }
    const action = lessonEditor.mode === "edit"
      ? () => updateLesson(slug, lessonEditor.lessonId, payload)
      : () => createLesson(slug, payload)
    runMutation(action, lessonEditor.mode === "edit" ? "Lesson updated." : "Lesson created.")
      .then((ok) => { if (ok) setLessonEditor(null) })
  }

  const confirmDelete = () => {
    if (!pendingDelete) return
    const { type, id } = pendingDelete
    runMutation(
      () => (type === "module" ? deleteModule(slug, id) : deleteLesson(slug, id)),
      type === "module" ? "Module deleted." : "Lesson deleted."
    ).then((ok) => { if (ok) setPendingDelete(null) })
  }

  const openCreateLesson = (moduleId) => {
    setModuleDraft(null)
    setLessonEditor({ mode: "create", moduleId, lessonId: null, form: { ...EMPTY_LESSON } })
  }

  const openEditLesson = (moduleId, lesson) => {
    setModuleDraft(null)
    setLessonEditor({
      mode: "edit",
      moduleId,
      lessonId: lesson.id,
      form: { ...EMPTY_LESSON, ...lesson, estimatedMinutes: lesson.estimatedMinutes ?? "" },
    })
  }

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-6xl px-4 py-8">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <Link to="/trainer/courses" className="text-[12px] text-[var(--cv-muted)] hover:text-emerald-800 dark:hover:text-emerald-300">
              ← Back to courses
            </Link>
            <h1 className="mt-2 text-[26px] font-black tracking-tight sm:text-[30px]">
              {curriculum?.courseTitle || "Curriculum"}
            </h1>
            {curriculum && (
              <div className="mt-2 flex flex-wrap items-center gap-2 text-[12px] text-[var(--cv-muted)]">
                <span className={`rounded-full border px-2.5 py-0.5 text-[10px] font-bold ${STATUS_STYLES[curriculum.courseStatus] || ""}`}>
                  {curriculum.courseStatus}
                </span>
                <span>{totalLessons} lesson{totalLessons === 1 ? "" : "s"}</span>
                <span>{modules.length} module{modules.length === 1 ? "" : "s"}</span>
                <span aria-live="polite" className="text-emerald-300">
                  {saveState === "saving" ? "Saving…" : saveState === "saved" ? "All changes saved" : ""}
                </span>
              </div>
            )}
          </div>
          <div className="flex flex-wrap gap-2">
            <Link to={`/trainer/courses/${slug}/content`} className="cv-secondary-btn !px-4 !py-2 text-sm">
              Content &amp; Cohorts
            </Link>
            <Link to={`/trainer/courses/${slug}/preview`} className="cv-secondary-btn !px-4 !py-2 text-sm">
              Preview
            </Link>
            <button
              type="button"
              onClick={() => load()}
              disabled={loading || working}
              className="cv-secondary-btn !px-4 !py-2 text-sm disabled:opacity-60"
            >
              Refresh
            </button>
          </div>
        </div>

        {error && (
          <div role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        {loading ? (
          <div className="mt-5"><SkeletonTable rows={4} columns={3} /></div>
        ) : (
          <div className="mt-5 grid gap-4 lg:grid-cols-[320px_1fr]">
            {/* Modules */}
            <aside className="cv-panel flex flex-col rounded-2xl p-4">
              <div className="flex items-center justify-between gap-2">
                <h2 className="text-[14px] font-black">Modules</h2>
                <button
                  type="button"
                  onClick={() => setModuleDraft({ mode: "create", title: "", description: "" })}
                  className="text-[12px] font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-lime-300"
                >
                  + Add module
                </button>
              </div>

              {modules.length === 0 && !moduleDraft ? (
                <div className="mt-2">
                  <EmptyState
                    icon="🧱"
                    title="No modules yet"
                    description="Add your first module to start building this course."
                  />
                </div>
              ) : (
                <ul className="mt-3 space-y-2">
                  {modules.map((module, index) => (
                    <li
                      key={module.id}
                      draggable={!working}
                      onDragStart={() => setDragModuleIdx(index)}
                      onDragOver={(e) => e.preventDefault()}
                      onDrop={() => dropModule(index)}
                      onDragEnd={() => setDragModuleIdx(null)}
                      className={`rounded-xl border p-2.5 transition cursor-grab active:cursor-grabbing ${
                        module.id === selectedModuleId
                          ? "border-emerald-500/60 bg-emerald-500/10"
                          : "border-[var(--cv-border)] hover:border-emerald-400/40"
                      }`}
                    >
                      <button
                        type="button"
                        onClick={() => setSelectedModuleId(module.id)}
                        className="flex w-full items-center justify-between gap-2 text-left"
                      >
                        <span className="text-[13px] font-bold">{module.title}</span>
                        <span className="text-[11px] text-[var(--cv-muted)]">{module.lessonCount}</span>
                      </button>
                      <div className="mt-2 flex flex-wrap items-center gap-2 text-[11px]">
                        <button
                          type="button"
                          aria-label={`Move module ${module.title} up`}
                          disabled={index === 0 || working}
                          onClick={() => moveModule(index, -1)}
                          className="rounded border border-[var(--cv-border)] px-2 py-0.5 disabled:opacity-40"
                        >
                          ↑
                        </button>
                        <button
                          type="button"
                          aria-label={`Move module ${module.title} down`}
                          disabled={index === modules.length - 1 || working}
                          onClick={() => moveModule(index, 1)}
                          className="rounded border border-[var(--cv-border)] px-2 py-0.5 disabled:opacity-40"
                        >
                          ↓
                        </button>
                        <button
                          type="button"
                          onClick={() => setModuleDraft({ mode: "edit", id: module.id, title: module.title, description: module.description || "" })}
                          aria-label={`Rename module ${module.title}`}
                          className="text-[var(--cv-muted)] hover:text-[var(--cv-text)]"
                        >
                          Rename
                        </button>
                        <button
                          type="button"
                          onClick={() => setPendingDelete({ type: "module", id: module.id, title: module.title })}
                          aria-label={`Delete module ${module.title}`}
                          className="ml-auto text-red-400 hover:text-red-300"
                        >
                          Delete
                        </button>
                      </div>
                    </li>
                  ))}
                </ul>
              )}

              {moduleDraft && (
                <form
                  className="mt-3 space-y-2 rounded-xl border border-emerald-500/40 bg-emerald-500/5 p-3"
                  onSubmit={(event) => {
                    event.preventDefault()
                    saveModule()
                  }}
                >
                  <p className="text-[12px] font-bold text-emerald-300">
                    {moduleDraft.mode === "edit" ? "Rename module" : "New module"}
                  </p>
                  <label className={LABEL} htmlFor="module-title">Module title *</label>
                  <input
                    id="module-title"
                    className="cv-input !py-2 text-sm"
                    value={moduleDraft.title}
                    onChange={(event) => setModuleDraft({ ...moduleDraft, title: event.target.value })}
                    placeholder="e.g. Getting started"
                    required
                  />
                  <label className={LABEL} htmlFor="module-description">Description</label>
                  <textarea
                    id="module-description"
                    className="cv-input !py-2 text-sm"
                    rows={2}
                    value={moduleDraft.description}
                    onChange={(event) => setModuleDraft({ ...moduleDraft, description: event.target.value })}
                  />
                  <div className="flex gap-2">
                    <button type="submit" disabled={working} className="cv-primary-btn !px-3 !py-1.5 text-[12px] disabled:opacity-60">
                      {moduleDraft.mode === "edit" ? "Save" : "Create"}
                    </button>
                    <button type="button" onClick={() => setModuleDraft(null)} className="cv-secondary-btn !px-3 !py-1.5 text-[12px]">
                      Cancel
                    </button>
                  </div>
                </form>
              )}
            </aside>

            {/* Lessons */}
            <section className="cv-panel rounded-2xl p-4">
              {!selectedModule ? (
                <EmptyState
                  icon="📖"
                  title="Select a module"
                  description="Create or select a module to manage its lessons."
                />
              ) : (
                <>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <h2 className="text-[14px] font-black">{selectedModule.title}</h2>
                      {selectedModule.description && (
                        <p className="text-[12px] text-[var(--cv-muted)]">{selectedModule.description}</p>
                      )}
                    </div>
                    <button
                      type="button"
                      onClick={() => openCreateLesson(selectedModule.id)}
                      className="cv-primary-btn !px-3 !py-1.5 text-[12px]"
                    >
                      + Add lesson
                    </button>
                  </div>

                  {selectedModule.lessons.length === 0 ? (
                    <div className="mt-3">
                      <EmptyState
                        icon="📝"
                        title="No lessons in this module"
                        description="Add a lesson to start writing content."
                      />
                    </div>
                  ) : (
                    <ul className="mt-3 divide-y divide-[var(--cv-border)]">
                      {selectedModule.lessons.map((lesson, index) => (
                        <li
                          key={lesson.id}
                          draggable={!working}
                          onDragStart={() => setDragLessonIdx(index)}
                          onDragOver={(e) => e.preventDefault()}
                          onDrop={() => dropLesson(selectedModule, index)}
                          onDragEnd={() => setDragLessonIdx(null)}
                          className="flex flex-wrap items-center gap-2 py-2.5 cursor-grab active:cursor-grabbing"
                        >
                          <span className="w-6 text-[11px] text-[var(--cv-muted)]">{index + 1}.</span>
                          <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${TYPE_STYLES[lesson.type] || ""}`}>
                            {lesson.type}
                          </span>
                          <span className="min-w-0 flex-1 truncate text-[13px] font-medium">{lesson.title}</span>
                          <button
                            type="button"
                            aria-label={`Move lesson ${lesson.title} up`}
                            disabled={index === 0 || working}
                            onClick={() => moveLesson(selectedModule, index, -1)}
                            className="rounded border border-[var(--cv-border)] px-2 py-0.5 text-[11px] disabled:opacity-40"
                          >
                            ↑
                          </button>
                          <button
                            type="button"
                            aria-label={`Move lesson ${lesson.title} down`}
                            disabled={index === selectedModule.lessons.length - 1 || working}
                            onClick={() => moveLesson(selectedModule, index, 1)}
                            className="rounded border border-[var(--cv-border)] px-2 py-0.5 text-[11px] disabled:opacity-40"
                          >
                            ↓
                          </button>
                          <select
                            aria-label={`Move lesson ${lesson.title} to another module`}
                            value=""
                            onChange={(event) => moveLessonToModule(selectedModule, lesson.id, event.target.value)}
                            disabled={working || modules.length < 2}
                            className="cv-input !w-auto !py-1 text-[11px]"
                          >
                            <option value="">Move to…</option>
                            {modules.filter((module) => module.id !== selectedModule.id).map((module) => (
                              <option key={module.id} value={module.id}>{module.title}</option>
                            ))}
                          </select>
                          <button
                            type="button"
                            onClick={() => openEditLesson(selectedModule.id, lesson)}
                            aria-label={`Edit lesson ${lesson.title}`}
                            className="text-[12px] font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-lime-300"
                          >
                            Edit
                          </button>
                          <button
                            type="button"
                            onClick={() => setPendingDelete({ type: "lesson", id: lesson.id, title: lesson.title })}
                            aria-label={`Delete lesson ${lesson.title}`}
                            className="text-[12px] text-red-400 hover:text-red-300"
                          >
                            Delete
                          </button>
                        </li>
                      ))}
                    </ul>
                  )}
                </>
              )}

              {/* Lesson editor */}
              {lessonEditor && (
                <form
                  className="mt-4 space-y-2 rounded-xl border border-emerald-500/40 bg-emerald-500/5 p-3"
                  onSubmit={(event) => {
                    event.preventDefault()
                    saveLesson()
                  }}
                >
                  <p className="text-[13px] font-bold text-emerald-300">
                    {lessonEditor.mode === "edit" ? "Edit lesson" : "New lesson"}
                  </p>
                  <div>
                    <label className={LABEL} htmlFor="lesson-title">Title *</label>
                    <input
                      id="lesson-title"
                      className="cv-input !py-2 text-sm"
                      value={lessonEditor.form.title}
                      onChange={(event) => setLessonEditor({ ...lessonEditor, form: { ...lessonEditor.form, title: event.target.value } })}
                      required
                    />
                  </div>
                  <div>
                    <label className={LABEL} htmlFor="lesson-description">Description *</label>
                    <textarea
                      id="lesson-description"
                      className="cv-input !py-2 text-sm"
                      rows={2}
                      value={lessonEditor.form.description}
                      onChange={(event) => setLessonEditor({ ...lessonEditor, form: { ...lessonEditor.form, description: event.target.value } })}
                      required
                    />
                  </div>
                  <div className="grid gap-2 sm:grid-cols-2">
                    <div>
                      <label className={LABEL} htmlFor="lesson-module">Module</label>
                      <select
                        id="lesson-module"
                        className="cv-input !py-2 text-sm"
                        value={lessonEditor.moduleId}
                        onChange={(event) => setLessonEditor({ ...lessonEditor, moduleId: Number(event.target.value) })}
                      >
                        {modules.map((module) => (
                          <option key={module.id} value={module.id}>{module.title}</option>
                        ))}
                      </select>
                    </div>
                    <div>
                      <label className={LABEL} htmlFor="lesson-minutes">Estimated minutes</label>
                      <input
                        id="lesson-minutes"
                        type="number"
                        min="0"
                        className="cv-input !py-2 text-sm"
                        value={lessonEditor.form.estimatedMinutes}
                        onChange={(event) => setLessonEditor({ ...lessonEditor, form: { ...lessonEditor.form, estimatedMinutes: event.target.value } })}
                      />
                    </div>
                  </div>
                  {LESSON_CONTENT_FIELDS.map((field) => (
                    <div key={field.name}>
                      <label className={LABEL} htmlFor={`lesson-${field.name}`}>{field.label}</label>
                      {field.textarea ? (
                        <textarea
                          id={`lesson-${field.name}`}
                          className="cv-input !py-2 text-sm"
                          rows={2}
                          value={lessonEditor.form[field.name]}
                          onChange={(event) => setLessonEditor({ ...lessonEditor, form: { ...lessonEditor.form, [field.name]: event.target.value } })}
                        />
                      ) : (
                        <input
                          id={`lesson-${field.name}`}
                          className="cv-input !py-2 text-sm"
                          value={lessonEditor.form[field.name]}
                          onChange={(event) => setLessonEditor({ ...lessonEditor, form: { ...lessonEditor.form, [field.name]: event.target.value } })}
                        />
                      )}
                    </div>
                  ))}
                  {lessonEditor.form.videoUrl && (
                    <div className="space-y-2 pt-1">
                      <p className="text-[11px] font-semibold uppercase tracking-wide text-[var(--cv-muted)]">Video Preview</p>
                      <div className="max-w-lg">
                        <VideoEmbedPreview url={lessonEditor.form.videoUrl} title={lessonEditor.form.title || "Lesson video"} />
                      </div>
                      {lessonEditor.mode === "edit" && (
                        <button
                          type="button"
                          disabled={working}
                          onClick={() =>
                            runMutation(
                              () =>
                                updateLessonVideo(slug, lessonEditor.lessonId, {
                                  videoUrl: lessonEditor.form.videoUrl,
                                  videoDurationSeconds: lessonEditor.form.estimatedMinutes
                                    ? Number(lessonEditor.form.estimatedMinutes) * 60
                                    : null,
                                }),
                              "Video metadata updated."
                            )
                          }
                          className="cv-secondary-btn !px-3 !py-1.5 text-[11px]"
                        >
                          Save video link only
                        </button>
                      )}
                    </div>
                  )}
                  <div className="flex gap-2 pt-1">
                    <button type="submit" disabled={working} className="cv-primary-btn !px-4 !py-2 text-[12px] disabled:opacity-60">
                      {working ? "Saving…" : "Save lesson"}
                    </button>
                    <button type="button" onClick={() => setLessonEditor(null)} className="cv-secondary-btn !px-4 !py-2 text-[12px]">
                      Cancel
                    </button>
                  </div>
                </form>
              )}
            </section>
          </div>
        )}
      </section>

      <ConfirmModal
        open={Boolean(pendingDelete)}
        title={pendingDelete?.type === "module" ? "Delete module?" : "Delete lesson?"}
        message={pendingDelete?.type === "module"
          ? `"${pendingDelete?.title}" must be empty before it can be deleted.`
          : `"${pendingDelete?.title}" is deleted only if it has no student progress, bookmarks or notes.`}
        confirmLabel="Delete"
        loading={working}
        onConfirm={confirmDelete}
        onCancel={() => (!working ? setPendingDelete(null) : null)}
      />
    </main>
  )
}

export default CurriculumBuilder
