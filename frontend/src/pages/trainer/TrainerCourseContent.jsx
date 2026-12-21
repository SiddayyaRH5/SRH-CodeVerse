import { useCallback, useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, ConfirmModal, EmptyState, Modal, Panel, StatusBadge, TableSkeleton, formatShortDate, getApiErrorMessage } from "../../components/management/ui"
import {
  addStudentToCohort,
  createCourseAnnouncement,
  createCourseCohort,
  createCourseProblem,
  createCourseProject,
  createCourseResource,
  deleteCourseAnnouncement,
  deleteCourseCohort,
  deleteCourseProblem,
  deleteCourseProject,
  deleteCourseResource,
  listCourseAnnouncements,
  listCourseCohorts,
  listCourseProblems,
  listCourseProjects,
  listCourseResources,
  removeStudentFromCohort,
  updateCourseAnnouncement,
  updateCourseCohort,
  updateCourseProblem,
  updateCourseProject,
  updateCourseResource,
} from "../../api/trainerCourseApi"

const TABS = [
  { id: "problems", label: "Problems" },
  { id: "projects", label: "Projects" },
  { id: "resources", label: "Resources" },
  { id: "announcements", label: "Announcements" },
  { id: "cohorts", label: "Cohorts" },
]

export default function TrainerCourseContent() {
  const { slug } = useParams()
  const [tab, setTab] = useState("problems")
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })
  const [modal, setModal] = useState({ open: false, item: null })
  const [form, setForm] = useState({})
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [rosterCohort, setRosterCohort] = useState(null)
  const [studentInput, setStudentInput] = useState("")

  const load = useCallback(() => {
    setLoading(true)
    const fetcher =
      tab === "problems"
        ? listCourseProblems
        : tab === "projects"
        ? listCourseProjects
        : tab === "resources"
        ? listCourseResources
        : tab === "announcements"
        ? listCourseAnnouncements
        : listCourseCohorts
    fetcher(slug)
      .then((res) => setItems(Array.isArray(res.data) ? res.data : []))
      .catch((err) => {
        setItems([])
        setBanner({ tone: "error", message: getApiErrorMessage(err, `Could not load ${tab}`) })
      })
      .finally(() => setLoading(false))
  }, [slug, tab])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    if (tab === "problems") {
      setForm({ title: "", statement: "", difficulty: "EASY", description: "", starterCode: "", exampleInput: "", exampleOutput: "" })
    } else if (tab === "projects") {
      setForm({ title: "", description: "", requirements: "", technologies: "", difficulty: "INTERMEDIATE", outcome: "" })
    } else if (tab === "resources") {
      setForm({ title: "", provider: "KodingTree", url: "", type: "GUIDE", description: "" })
    } else if (tab === "announcements") {
      setForm({ title: "", body: "" })
    } else {
      setForm({ name: "", code: "", startDate: "", endDate: "", capacity: 50, status: "UPCOMING" })
    }
    setModal({ open: true, item: null })
  }

  const openEdit = (item) => {
    setForm({ ...item })
    setModal({ open: true, item })
  }

  const handleSave = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      const id = modal.item?.id
      if (tab === "problems") {
        if (id) await updateCourseProblem(slug, id, form)
        else await createCourseProblem(slug, form)
      } else if (tab === "projects") {
        if (id) await updateCourseProject(slug, id, form)
        else await createCourseProject(slug, form)
      } else if (tab === "resources") {
        if (id) await updateCourseResource(slug, id, form)
        else await createCourseResource(slug, form)
      } else if (tab === "announcements") {
        if (id) await updateCourseAnnouncement(slug, id, form)
        else await createCourseAnnouncement(slug, form)
      } else {
        if (id) await updateCourseCohort(slug, id, form)
        else await createCourseCohort(slug, form)
      }
      setBanner({ tone: "success", message: "Saved successfully." })
      setModal({ open: false, item: null })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save item") })
    } finally {
      setSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deleteTarget) return
    setSaving(true)
    try {
      const id = deleteTarget.id
      if (tab === "problems") await deleteCourseProblem(slug, id)
      else if (tab === "projects") await deleteCourseProject(slug, id)
      else if (tab === "resources") await deleteCourseResource(slug, id)
      else if (tab === "announcements") await deleteCourseAnnouncement(slug, id)
      else await deleteCourseCohort(slug, id)
      setBanner({ tone: "success", message: "Deleted successfully." })
      setDeleteTarget(null)
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to delete item") })
    } finally {
      setSaving(false)
    }
  }

  const handleAddStudent = async (e) => {
    e.preventDefault()
    if (!rosterCohort || !studentInput.trim()) return
    setSaving(true)
    try {
      await addStudentToCohort(slug, rosterCohort.id, studentInput.trim())
      setStudentInput("")
      setBanner({ tone: "success", message: "Student added to cohort." })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to add student") })
    } finally {
      setSaving(false)
    }
  }

  const handleRemoveStudent = async (cohortId, studentId) => {
    try {
      await removeStudentFromCohort(slug, cohortId, studentId)
      setBanner({ tone: "success", message: "Student removed from cohort." })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err) })
    }
  }

  return (
    <ManagementShell
      mode="trainer"
      title={`Course Content · ${slug}`}
      subtitle="Manage practice problems, capstone projects, resources, announcements, and student cohorts."
      actions={
        <div className="flex gap-2">
          <Link to={`/trainer/courses/${slug}/preview`} className="rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] px-3.5 py-2 text-sm font-medium text-[var(--cv-text)]">
            Preview Course
          </Link>
          <button type="button" onClick={openCreate} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700">
            + Add {tab.slice(0, -1)}
          </button>
        </div>
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <div className="mb-4 flex flex-wrap gap-2 border-b border-[var(--cv-border)]">
        {TABS.map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setTab(t.id)}
            className={`px-4 py-2 text-sm font-semibold border-b-2 ${
              tab === t.id ? "border-emerald-600 text-emerald-700 dark:text-emerald-400" : "border-transparent text-[var(--cv-muted)]"
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      <Panel>
        {loading ? (
          <TableSkeleton rows={5} />
        ) : items.length === 0 ? (
          <EmptyState title={`No ${tab} yet`} description={`Add your first item for ${slug}.`} />
        ) : (
          <div className="divide-y divide-[var(--cv-border)]">
            {items.map((item) => (
              <div key={item.id} className="py-3 flex flex-wrap items-start justify-between gap-3">
                <div className="min-w-0 flex-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <h3 className="text-sm font-semibold text-[var(--cv-text)]">{item.title || item.name}</h3>
                    {item.difficulty && <StatusBadge value={item.difficulty} />}
                    {item.status && <StatusBadge value={item.status} />}
                    {item.type && <StatusBadge value={item.type} />}
                  </div>
                  {(item.statement || item.description || item.body) && (
                    <p className="mt-1 text-xs text-[var(--cv-muted)] line-clamp-2">{item.statement || item.description || item.body}</p>
                  )}
                  {item.url && <p className="mt-1 text-xs font-mono text-emerald-700 dark:text-emerald-400 truncate">{item.url}</p>}
                  {tab === "cohorts" && (
                    <p className="mt-1 text-xs text-[var(--cv-muted)]">
                      Code: {item.code || "—"} · Capacity: {item.capacity ?? "∞"} · Enrolled: {item.students?.length ?? item.enrolledCount ?? 0} · Start: {formatShortDate(item.startDate)}
                    </p>
                  )}
                  {tab === "cohorts" && item.students?.length > 0 && (
                    <div className="mt-2 flex flex-wrap gap-1.5">
                      {item.students.map((s) => (
                        <span key={s.id} className="inline-flex items-center gap-1 rounded-md border border-[var(--cv-border)] px-2 py-0.5 text-[11px] text-[var(--cv-text)]">
                          @{s.username}
                          <button type="button" onClick={() => handleRemoveStudent(item.id, s.id)} className="text-red-500 hover:text-red-700" aria-label={`Remove ${s.username}`}>×</button>
                        </span>
                      ))}
                    </div>
                  )}
                </div>
                <div className="flex items-center gap-3 text-xs whitespace-nowrap">
                  {tab === "cohorts" && (
                    <button type="button" onClick={() => setRosterCohort(item)} className="font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                      + Add Student
                    </button>
                  )}
                  <button type="button" onClick={() => openEdit(item)} className="font-medium text-emerald-700 dark:text-emerald-400 hover:underline">Edit</button>
                  <button type="button" onClick={() => setDeleteTarget(item)} className="font-medium text-red-600 dark:text-red-400 hover:underline">Delete</button>
                </div>
              </div>
            ))}
          </div>
        )}
      </Panel>

      <Modal open={modal.open} title={`${modal.item ? "Edit" : "New"} ${tab.slice(0, -1)}`} onClose={() => setModal({ open: false, item: null })}>
        <form onSubmit={handleSave} className="space-y-3 text-sm">
          {tab === "cohorts" ? (
            <>
              <div>
                <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Cohort Name</label>
                <input required value={form.name || ""} onChange={(e) => setForm({ ...form, name: e.target.value })} className="cv-input !py-2 w-full" />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Code</label>
                  <input value={form.code || ""} onChange={(e) => setForm({ ...form, code: e.target.value })} className="cv-input !py-2 w-full" />
                </div>
                <div>
                  <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Capacity</label>
                  <input type="number" min={1} value={form.capacity ?? 50} onChange={(e) => setForm({ ...form, capacity: Number(e.target.value) })} className="cv-input !py-2 w-full" />
                </div>
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Start Date</label>
                  <input type="date" value={form.startDate || ""} onChange={(e) => setForm({ ...form, startDate: e.target.value })} className="cv-input !py-2 w-full" />
                </div>
                <div>
                  <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">End Date</label>
                  <input type="date" value={form.endDate || ""} onChange={(e) => setForm({ ...form, endDate: e.target.value })} className="cv-input !py-2 w-full" />
                </div>
              </div>
              <div>
                <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Status</label>
                <select value={form.status || "UPCOMING"} onChange={(e) => setForm({ ...form, status: e.target.value })} className="cv-input !py-2 w-full">
                  <option value="UPCOMING">UPCOMING</option>
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="COMPLETED">COMPLETED</option>
                  <option value="ARCHIVED">ARCHIVED</option>
                </select>
              </div>
            </>
          ) : (
            <>
              <div>
                <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Title</label>
                <input required value={form.title || ""} onChange={(e) => setForm({ ...form, title: e.target.value })} className="cv-input !py-2 w-full" />
              </div>
              {tab === "problems" && (
                <>
                  <div>
                    <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Difficulty</label>
                    <select value={form.difficulty || "EASY"} onChange={(e) => setForm({ ...form, difficulty: e.target.value })} className="cv-input !py-2 w-full">
                      <option value="EASY">EASY</option>
                      <option value="MEDIUM">MEDIUM</option>
                      <option value="HARD">HARD</option>
                    </select>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Problem Statement</label>
                    <textarea required rows={3} value={form.statement || ""} onChange={(e) => setForm({ ...form, statement: e.target.value })} className="cv-input !py-2 w-full" />
                  </div>
                </>
              )}
              {tab === "resources" && (
                <>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Type</label>
                      <select value={form.type || "GUIDE"} onChange={(e) => setForm({ ...form, type: e.target.value })} className="cv-input !py-2 w-full">
                        <option value="GUIDE">GUIDE</option>
                        <option value="DOCS">DOCS</option>
                        <option value="VIDEO">VIDEO</option>
                        <option value="PDF">PDF</option>
                        <option value="GITHUB">GITHUB</option>
                        <option value="LINK">LINK</option>
                      </select>
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Provider</label>
                      <input value={form.provider || ""} onChange={(e) => setForm({ ...form, provider: e.target.value })} placeholder="KodingTree" className="cv-input !py-2 w-full" />
                    </div>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">URL</label>
                    <input type="url" required value={form.url || ""} onChange={(e) => setForm({ ...form, url: e.target.value })} placeholder="https://" className="cv-input !py-2 w-full" />
                  </div>
                </>
              )}
              <div>
                <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">{tab === "announcements" ? "Message" : "Description"}</label>
                <textarea
                  required={tab === "announcements" || tab === "projects"}
                  rows={3}
                  value={(tab === "announcements" ? form.body : form.description) || ""}
                  onChange={(e) =>
                    setForm({ ...form, [tab === "announcements" ? "body" : "description"]: e.target.value })
                  }
                  className="cv-input !py-2 w-full"
                />
              </div>
              {tab === "problems" && (
                <>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Example Input</label>
                      <textarea rows={2} value={form.exampleInput || ""} onChange={(e) => setForm({ ...form, exampleInput: e.target.value })} className="cv-input !py-2 w-full font-mono text-xs" />
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Example Output</label>
                      <textarea rows={2} value={form.exampleOutput || ""} onChange={(e) => setForm({ ...form, exampleOutput: e.target.value })} className="cv-input !py-2 w-full font-mono text-xs" />
                    </div>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Starter Code (optional)</label>
                    <textarea rows={3} value={form.starterCode || ""} onChange={(e) => setForm({ ...form, starterCode: e.target.value })} className="cv-input !py-2 w-full font-mono text-xs" />
                  </div>
                </>
              )}
              {tab === "projects" && (
                <>
                  <div className="grid grid-cols-2 gap-3">
                    <div>
                      <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Difficulty</label>
                      <select value={form.difficulty || "INTERMEDIATE"} onChange={(e) => setForm({ ...form, difficulty: e.target.value })} className="cv-input !py-2 w-full">
                        <option value="BEGINNER">BEGINNER</option>
                        <option value="INTERMEDIATE">INTERMEDIATE</option>
                        <option value="ADVANCED">ADVANCED</option>
                      </select>
                    </div>
                    <div>
                      <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Technologies</label>
                      <input value={form.technologies || ""} onChange={(e) => setForm({ ...form, technologies: e.target.value })} placeholder="Java, Spring Boot, MySQL" className="cv-input !py-2 w-full" />
                    </div>
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Requirements</label>
                    <textarea rows={3} value={form.requirements || ""} onChange={(e) => setForm({ ...form, requirements: e.target.value })} className="cv-input !py-2 w-full" />
                  </div>
                  <div>
                    <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Expected Outcome</label>
                    <textarea rows={2} value={form.outcome || ""} onChange={(e) => setForm({ ...form, outcome: e.target.value })} className="cv-input !py-2 w-full" />
                  </div>
                </>
              )}
            </>
          )}
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setModal({ open: false, item: null })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white">
              {saving ? "Saving..." : "Save"}
            </button>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(rosterCohort)} title={`Add Student · ${rosterCohort?.name || ""}`} onClose={() => setRosterCohort(null)}>
        <form onSubmit={handleAddStudent} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Student username or email</label>
            <input required value={studentInput} onChange={(e) => setStudentInput(e.target.value)} placeholder="student_username or email" className="cv-input !py-2 w-full" />
          </div>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setRosterCohort(null)} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white">Add</button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={Boolean(deleteTarget)}
        title={`Delete ${tab.slice(0, -1)}`}
        message={`Delete "${deleteTarget?.title || deleteTarget?.name}"?`}
        confirmLabel="Delete"
        danger
        busy={saving}
        onCancel={() => setDeleteTarget(null)}
        onConfirm={handleDelete}
      />
    </ManagementShell>
  )
}
