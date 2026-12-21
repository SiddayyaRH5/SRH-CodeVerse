import { useCallback, useEffect, useMemo, useState } from "react"
import { Link } from "react-router-dom"
import {
  archiveTrainerCourse,
  deleteTrainerCourse,
  listTrainerCourses,
  publishTrainerCourse,
} from "../../api/trainerCourseApi"
import ConfirmModal from "../../components/common/ConfirmModal"
import EmptyState from "../../components/common/EmptyState"
import { SkeletonCards } from "../../components/common/Skeleton"
import { useToast } from "../../context/ToastContext"
import ManagementShell from "../../components/management/ManagementShell"
import { StatusBadge } from "../../components/management/ui"

const FILTERS = ["ALL", "DRAFT", "PUBLISHED", "ARCHIVED"]

const STATUS_STYLES = {
  DRAFT: "bg-amber-400/15 text-amber-300 border-amber-400/30",
  PUBLISHED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300 border-emerald-400/30",
  ARCHIVED: "bg-slate-400/15 text-slate-300 border-slate-400/30",
}

const CONFIRMATION = {
  publish: { title: "Publish course?", message: "Enrolled and new students will be able to see the course.", confirmLabel: "Publish", danger: false },
  unpublish: { title: "Unpublish course?", message: "The course will be hidden from students until it is published again.", confirmLabel: "Unpublish", danger: true },
  archive: { title: "Archive course?", message: "The course is unpublished and kept with all its learning records.", confirmLabel: "Archive", danger: true },
  restore: { title: "Restore course?", message: "The course returns to draft state. Publish it when it is ready.", confirmLabel: "Restore", danger: false },
  delete: { title: "Delete course?", message: "This performs a soft delete: the course is archived and all progress, payments and certificates are preserved.", confirmLabel: "Delete", danger: true },
}

function TrainerCourses() {
  const [courses, setCourses] = useState([])
  const [total, setTotal] = useState(0)
  const [filter, setFilter] = useState("ALL")
  const [search, setSearch] = useState("")
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")
  const [pending, setPending] = useState(null)
  const [working, setWorking] = useState(false)
  const { showToast } = useToast()

  const load = useCallback(async () => {
    setLoading(true)
    setError("")
    try {
      const response = await listTrainerCourses(filter === "ALL" ? undefined : { status: filter })
      setCourses(response.data?.items ?? [])
      setTotal(response.data?.total ?? 0)
    } catch (err) {
      setCourses([])
      setTotal(0)
      setError(err.response?.data?.message || "Could not load your courses.")
    } finally {
      setLoading(false)
    }
  }, [filter])

  useEffect(() => {
    load()
  }, [load])

  const filtered = useMemo(() => {
    const term = search.trim().toLowerCase()
    if (!term) return courses
    return courses.filter((course) =>
      `${course.title} ${course.slug} ${course.category}`.toLowerCase().includes(term)
    )
  }, [courses, search])

  const runPendingAction = async () => {
    if (!pending) return
    const { action, course } = pending
    setWorking(true)
    try {
      if (action === "publish") await publishTrainerCourse(course.slug, true)
      if (action === "unpublish") await publishTrainerCourse(course.slug, false)
      if (action === "archive") await archiveTrainerCourse(course.slug, true)
      if (action === "restore") await archiveTrainerCourse(course.slug, false)
      if (action === "delete") await deleteTrainerCourse(course.slug)
      showToast?.("Course updated.", "success")
      setPending(null)
      await load()
    } catch (err) {
      showToast?.(err.response?.data?.message || "The action failed.", "error")
    } finally {
      setWorking(false)
    }
  }

  return (
    <ManagementShell
      mode="trainer"
      title="My Courses"
      subtitle="Manage courses you own or are assigned to. Edit curriculum, content, students, assignments, and assessments."
      actions={
        <Link to="/trainer/courses/new" className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700">
          + Create Course
        </Link>
      }
    >
      <section className="relative z-10 w-full">

        <div className="mt-5 flex flex-wrap items-center gap-2">
          {FILTERS.map((option) => (
            <button
              key={option}
              type="button"
              onClick={() => setFilter(option)}
              className={`rounded-full border px-3 py-1.5 text-[12px] font-bold transition ${
                filter === option
                  ? "border-emerald-500/70 bg-emerald-500/15 text-emerald-800 dark:text-emerald-200"
                  : "border-[var(--cv-border)] text-[var(--cv-muted)] hover:border-emerald-400/50"
              }`}
            >
              {option}
            </button>
          ))}
          <input
            type="search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Search your courses..."
            aria-label="Search your courses"
            className="cv-input ml-auto w-full max-w-xs !py-2 text-sm"
          />
        </div>

        {error && (
          <div role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        )}

        <div className="mt-5">
          {loading ? (
            <SkeletonCards count={3} className="xl:grid-cols-3" />
          ) : courses.length === 0 ? (
            <div className="cv-panel">
              <EmptyState
                icon="📚"
                title={filter === "ALL" ? "No courses yet" : `No ${filter.toLowerCase()} courses`}
                description="Create a course to start building your curriculum and enrolling students."
                actionLabel="Create your first course"
                actionTo="/trainer/courses/new"
              />
            </div>
          ) : filtered.length === 0 ? (
            <div className="cv-panel">
              <EmptyState
                icon="🔍"
                title="No courses match your search"
                description="Try a different title, slug or category."
              />
            </div>
          ) : (
            <>
              <p className="mb-3 text-[12px] text-[var(--cv-muted)]">
                {filtered.length} of {total} course{total === 1 ? "" : "s"}
              </p>
              <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                {filtered.map((course) => (
                  <article
                    key={course.id}
                    className="cv-panel flex flex-col gap-3 rounded-2xl p-4 transition hover:-translate-y-0.5 hover:border-emerald-400/40"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="flex flex-wrap items-center gap-1.5">
                        <span className={`rounded-full border px-2.5 py-0.5 text-[10px] font-bold ${STATUS_STYLES[course.status] || ""}`}>
                          {course.status}
                        </span>
                        {course.approvalStatus && course.approvalStatus !== "APPROVED" && (
                          <StatusBadge value={course.approvalStatus} />
                        )}
                      </div>
                      <span className="text-[11px] text-[var(--cv-muted)]">
                        {course.courseType === "PAID" ? `${course.currency} ${course.price}` : "Free"}
                      </span>
                    </div>

                    <div>
                      <h2 className="text-[15px] font-bold leading-5">{course.title}</h2>
                      <p className="mt-1 text-[12px] text-[var(--cv-muted)]">{course.shortDescription}</p>
                      <p className="mt-1 font-mono text-[11px] text-[var(--cv-subtle)]">{course.slug}</p>
                    </div>

                    <div className="flex flex-wrap gap-3 text-[11px] text-[var(--cv-muted)]">
                      <span>📖 {course.lessonCount ?? 0} lessons</span>
                      <span>👥 {course.enrolledStudents ?? 0} students</span>
                      <span>🧩 {course.problemCount ?? 0} problems</span>
                    </div>

                    <div className="mt-auto flex flex-wrap items-center gap-3 border-t border-[var(--cv-border)] pt-3 text-[12px]">
                      <Link to={`/trainer/courses/${course.slug}/edit`} className="font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-lime-300">
                        Edit
                      </Link>
                      <Link to={`/trainer/courses/${course.slug}/curriculum`} className="font-bold text-emerald-700 dark:text-lime-300 hover:text-emerald-800 dark:hover:text-emerald-300">
                        Curriculum
                      </Link>
                      <Link to={`/trainer/courses/${course.slug}/content`} className="font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-emerald-300">
                        Content
                      </Link>
                      <Link to={`/trainer/courses/${course.slug}/preview`} className="font-bold text-[var(--cv-muted)] hover:text-[var(--cv-text)]">
                        Preview
                      </Link>
                      <Link to={`/trainer/courses/${course.slug}/students`} className="font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-emerald-300">
                        Students
                      </Link>
                      <Link to={`/trainer/courses/${course.slug}/assignments`} className="font-bold text-amber-400 hover:text-amber-300">
                        Assignments
                      </Link>
                      <Link to={`/trainer/courses/${course.slug}/assessments`} className="font-bold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-emerald-300">
                        Assessments
                      </Link>
                      {course.status === "PUBLISHED" ? (
                        <button type="button" onClick={() => setPending({ action: "unpublish", course })} className="text-[var(--cv-muted)] hover:text-[var(--cv-text)]">
                          Unpublish
                        </button>
                      ) : course.status === "ARCHIVED" ? (
                        <button type="button" onClick={() => setPending({ action: "restore", course })} className="text-[var(--cv-muted)] hover:text-[var(--cv-text)]">
                          Restore
                        </button>
                      ) : (
                        <button type="button" onClick={() => setPending({ action: "publish", course })} className="text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-emerald-300">
                          Publish
                        </button>
                      )}
                      {course.status !== "ARCHIVED" && (
                        <button type="button" onClick={() => setPending({ action: "archive", course })} className="text-[var(--cv-muted)] hover:text-[var(--cv-text)]">
                          Archive
                        </button>
                      )}
                      <button type="button" onClick={() => setPending({ action: "delete", course })} className="ml-auto text-red-400 hover:text-red-300">
                        Delete
                      </button>
                    </div>
                  </article>
                ))}
              </div>
            </>
          )}
        </div>
      </section>

      <ConfirmModal
        open={Boolean(pending)}
        title={pending ? CONFIRMATION[pending.action].title : ""}
        message={pending ? CONFIRMATION[pending.action].message : ""}
        confirmLabel={pending ? CONFIRMATION[pending.action].confirmLabel : "Confirm"}
        danger={pending ? CONFIRMATION[pending.action].danger : true}
        loading={working}
        onConfirm={runPendingAction}
        onCancel={() => (!working ? setPending(null) : null)}
      />
    </ManagementShell>
  )
}

export default TrainerCourses
