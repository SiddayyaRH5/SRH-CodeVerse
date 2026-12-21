import { useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import ManagementShell from "../../components/management/ManagementShell"
import VideoEmbedPreview, { isSafeHttpUrl } from "../../components/management/VideoEmbedPreview"
import { Banner, Panel, StatusBadge, TableSkeleton, getApiErrorMessage } from "../../components/management/ui"
import { getTrainerCoursePreview } from "../../api/trainerCourseApi"

export default function TrainerCoursePreview() {
  const { slug } = useParams()
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  useEffect(() => {
    setLoading(true)
    getTrainerCoursePreview(slug)
      .then((res) => {
        if (res.data && typeof res.data === "object" && !Array.isArray(res.data)) {
          setData(res.data)
        } else {
          setError("Could not reach the backend API for course preview.")
        }
      })
      .catch((err) => setError(getApiErrorMessage(err, "Unable to load course preview")))
      .finally(() => setLoading(false))
  }, [slug])

  const course = data?.course || {}
  const modules = data?.modules || []

  return (
    <ManagementShell
      mode="trainer"
      title={course.title || `Preview · ${slug}`}
      subtitle="Read-only preview of how students experience this course."
      actions={
        <div className="flex gap-2">
          <Link to={`/trainer/courses/${slug}/curriculum`} className="rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] px-3.5 py-2 text-sm font-medium text-[var(--cv-text)]">
            Edit Curriculum
          </Link>
          <Link to={`/trainer/courses/${slug}/edit`} className="rounded-xl bg-emerald-600 px-3.5 py-2 text-sm font-semibold text-white">
            Edit Details
          </Link>
        </div>
      }
    >
      <Banner tone="error" message={error} onDismiss={() => setError("")} />
      {loading ? (
        <Panel><TableSkeleton rows={6} /></Panel>
      ) : data ? (
        <div className="space-y-6">
          <Panel title="Course Overview">
            <div className="flex flex-wrap items-center gap-2 mb-3">
              <StatusBadge value={course.status} />
              <StatusBadge value={course.approvalStatus} />
              <StatusBadge value={course.courseType} />
              {course.language && <span className="text-xs text-[var(--cv-muted)]">{course.language}</span>}
            </div>
            <p className="text-sm text-[var(--cv-text)] font-medium">{course.shortDescription}</p>
            {course.detailedDescription && (
              <p className="mt-2 text-sm text-[var(--cv-muted)] whitespace-pre-line">{course.detailedDescription}</p>
            )}
          </Panel>

          <Panel title={`Curriculum (${modules.length} modules)`}>
            {modules.length === 0 ? (
              <p className="text-sm text-[var(--cv-muted)]">No modules added yet.</p>
            ) : (
              <div className="space-y-4">
                {modules.map((mod, idx) => (
                  <div key={mod.id || idx} className="rounded-xl border border-[var(--cv-border)] p-4">
                    <h3 className="font-semibold text-[var(--cv-text)]">
                      Module {idx + 1}: {mod.title}
                    </h3>
                    {mod.description && <p className="text-xs text-[var(--cv-muted)] mt-0.5">{mod.description}</p>}
                    <div className="mt-3 space-y-3">
                      {(mod.lessons || []).map((lesson, li) => (
                        <div key={lesson.id || li} className="rounded-lg bg-[var(--cv-surface-2)] p-3">
                          <p className="text-sm font-medium text-[var(--cv-text)]">
                            {li + 1}. {lesson.title}
                          </p>
                          {lesson.description && <p className="text-xs text-[var(--cv-muted)] mt-0.5">{lesson.description}</p>}
                          {lesson.videoUrl && (
                            <div className="mt-2 max-w-xl">
                              <VideoEmbedPreview url={lesson.videoUrl} title={lesson.title} />
                            </div>
                          )}
                        </div>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Panel>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            <Panel title={`Problems (${data.problems?.length || 0})`}>
              <ul className="space-y-1.5 text-sm text-[var(--cv-text)]">
                {(data.problems || []).map((p) => <li key={p.id}>• {p.title}</li>)}
              </ul>
            </Panel>
            <Panel title={`Projects (${data.projects?.length || 0})`}>
              <ul className="space-y-1.5 text-sm text-[var(--cv-text)]">
                {(data.projects || []).map((p) => <li key={p.id}>• {p.title}</li>)}
              </ul>
            </Panel>
            <Panel title={`Resources (${data.resources?.length || 0})`}>
              <ul className="space-y-1.5 text-sm">
                {(data.resources || []).map((r) => (
                  <li key={r.id}>
                    {isSafeHttpUrl(r.url) ? (
                      <a href={r.url} target="_blank" rel="noopener noreferrer" className="text-emerald-700 dark:text-emerald-400 hover:underline">
                        {r.title}
                      </a>
                    ) : (
                      <span className="text-[var(--cv-text)]">{r.title}</span>
                    )}
                  </li>
                ))}
              </ul>
            </Panel>
          </div>
        </div>
      ) : null}
    </ManagementShell>
  )
}
