import { useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import { getStudentCourseProgress } from "../../api/trainerCourseStudentsApi"
import { SkeletonTable } from "../../components/common/Skeleton"

const STATUS_BADGE = {
  NOT_STARTED: "bg-slate-400/15 text-slate-300",
  IN_PROGRESS: "bg-lime-500/15 text-lime-800 dark:text-lime-300",
  COMPLETED: "bg-emerald-500/15 text-emerald-800 dark:text-emerald-800 dark:text-emerald-300",
  NO_CURRICULUM: "bg-amber-400/15 text-amber-300",
}

function StudentCourseProgress() {
  const { slug, studentId } = useParams()
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  useEffect(() => {
    let active = true
    getStudentCourseProgress(slug, studentId)
      .then((response) => active && setData(response.data))
      .catch((err) => active && setError(err.response?.data?.message || "Could not load the student progress."))
      .finally(() => active && setLoading(false))
    return () => {
      active = false
    }
  }, [slug, studentId])

  if (loading) {
    return (
      <main className="cv-premium-page">
        <section className="mx-auto w-full max-w-5xl px-4 py-8">
          <SkeletonTable rows={4} columns={3} />
        </section>
      </main>
    )
  }

  return (
    <main className="cv-premium-page relative overflow-hidden">
      <div className="cv-hero-orb cv-orb-purple" aria-hidden="true" />
      <div className="cv-hero-orb cv-orb-cyan" aria-hidden="true" />
      <section className="relative z-10 mx-auto w-full max-w-5xl px-4 py-8">
        <Link to={`/trainer/courses/${slug}/students`} className="text-[12px] text-[var(--cv-muted)] hover:text-emerald-800 dark:hover:text-emerald-300">
          ← Back to course students
        </Link>

        {error ? (
          <div role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-[13px] text-red-400">
            {error}
          </div>
        ) : data && (
          <>
            <div className="mt-2 flex flex-wrap items-center justify-between gap-3">
              <div>
                <h1 className="text-[26px] font-black tracking-tight">{data.student.username}</h1>
                <p className="text-[12px] text-[var(--cv-muted)]">{data.student.email}</p>
              </div>
              <span className={`rounded-full px-3 py-1 text-[11px] font-bold ${STATUS_BADGE[data.progress.status] || ""}`}>
                {data.progress.status}
              </span>
            </div>

            <div className="mt-5 grid gap-4 md:grid-cols-[1fr_1.4fr]">
              <div className="cv-panel rounded-2xl p-4">
                <h2 className="text-[13px] font-black">Progress overview</h2>
                <div className="mt-3 flex items-end gap-2">
                  <span className="text-4xl font-black">{data.progress.progressPercent}%</span>
                  <span className="pb-1 text-[12px] text-[var(--cv-muted)]">complete</span>
                </div>
                <div className="mt-2 h-2 overflow-hidden rounded-full bg-[var(--cv-surface-2)]">
                  <div
                    className="h-full rounded-full bg-gradient-to-r from-emerald-500 to-lime-400"
                    style={{ width: `${data.progress.progressPercent}%` }}
                  />
                </div>
                <dl className="mt-4 space-y-1.5 text-[12px]">
                  <div className="flex justify-between"><dt className="text-[var(--cv-muted)]">Completed lessons</dt><dd>{data.progress.completedLessons}</dd></div>
                  <div className="flex justify-between"><dt className="text-[var(--cv-muted)]">Total lessons</dt><dd>{data.progress.totalLessons}</dd></div>
                  <div className="flex justify-between"><dt className="text-[var(--cv-muted)]">Remaining</dt><dd>{data.progress.remainingLessons}</dd></div>
                  <div className="flex justify-between"><dt className="text-[var(--cv-muted)]">XP earned</dt><dd>{data.enrollment.xpEarned ?? 0}</dd></div>
                  <div className="flex justify-between"><dt className="text-[var(--cv-muted)]">Last progress update</dt><dd>{data.enrollment.lastProgressAt ? new Date(data.enrollment.lastProgressAt).toLocaleString() : "—"}</dd></div>
                  <div className="flex justify-between"><dt className="text-[var(--cv-muted)]">Enrollment date</dt><dd>Not recorded</dd></div>
                </dl>
                <p className="mt-3 text-[11px] leading-4 text-[var(--cv-muted)]">
                  Time spent, login history and watch duration are not recorded by the platform and
                  are therefore not shown.
                </p>
              </div>

              <div className="cv-panel rounded-2xl p-4">
                <h2 className="text-[13px] font-black">Module-wise progress</h2>
                {data.modules.length === 0 ? (
                  <p className="mt-3 text-[12px] text-[var(--cv-muted)]">This course has no lessons yet.</p>
                ) : (
                  <div className="mt-3 space-y-4">
                    {data.modules.map((module) => (
                      <div key={`${module.moduleOrder}-${module.moduleName}`}>
                        <div className="flex items-center justify-between text-[12px] font-bold">
                          <span>{module.moduleName}</span>
                          <span className="text-[var(--cv-muted)]">
                            {module.lessons.filter((lesson) => lesson.completed).length}/{module.lessons.length}
                          </span>
                        </div>
                        <ul className="mt-1.5 space-y-1">
                          {module.lessons.map((lesson) => (
                            <li key={lesson.lessonId} className="flex items-center gap-2 text-[12px]">
                              <span
                                aria-hidden="true"
                                className={`grid h-4 w-4 shrink-0 place-items-center rounded-full text-[9px] ${
                                  lesson.completed ? "bg-emerald-500 text-white" : "border border-[var(--cv-border)] text-[var(--cv-muted)]"
                                }`}
                              >
                                {lesson.completed ? "✓" : ""}
                              </span>
                              <span className={lesson.completed ? "text-[var(--cv-text)]" : "text-[var(--cv-muted)]"}>
                                {lesson.title}
                              </span>
                              {lesson.current && (
                                <span className="rounded-full bg-lime-500/15 px-2 py-0.5 text-[10px] font-bold text-lime-800 dark:text-lime-300">
                                  Current
                                </span>
                              )}
                              <span className="ml-auto text-[10px] text-[var(--cv-muted)]">
                                {lesson.completed ? "Completed" : lesson.current ? "In progress" : "Not started"}
                              </span>
                            </li>
                          ))}
                        </ul>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </>
        )}
      </section>
    </main>
  )
}

export default StudentCourseProgress
