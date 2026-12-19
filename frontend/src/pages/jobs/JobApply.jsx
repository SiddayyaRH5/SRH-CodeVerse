import { useEffect, useState } from "react"
import { Link, useNavigate, useParams } from "react-router-dom"
import { applyToJob, getJob } from "../../api/jobApi"
import { listResumes } from "../../api/resumeApi"
import { getCareerProfile } from "../../api/careerApi"

function JobApply() {
  const { jobId } = useParams()
  const navigate = useNavigate()
  const [job, setJob] = useState(null)
  const [resumes, setResumes] = useState([])
  const [profile, setProfile] = useState(null)
  const [form, setForm] = useState({ resumeId: "", coverLetter: "", answers: {} })
  const [error, setError] = useState("")
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    let active = true
    getJob(jobId).then((response) => { if (active) setJob(response.data) }).catch(() => {})
    listResumes().then((response) => { if (active) setResumes(response.data) }).catch(() => {})
    getCareerProfile().then((response) => { if (active) setProfile(response.data) }).catch(() => {})
    return () => { active = false }
  }, [jobId])

  const setAnswer = (question, value) => {
    setForm((previous) => ({ ...previous, answers: { ...previous.answers, [question]: value } }))
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setSubmitting(true)
    setError("")
    try {
      await applyToJob(jobId, {
        resumeId: form.resumeId ? Number(form.resumeId) : null,
        coverLetter: form.coverLetter,
        answers: form.answers,
      })
      navigate("/dashboard/career")
    } catch (err) {
      setError(err.response?.data?.message || "Could not submit your application")
    } finally {
      setSubmitting(false)
    }
  }

  if (!job) {
    return <p className="mx-auto max-w-3xl px-4 py-10 text-[var(--cv-muted)]">Loading application form…</p>
  }

  const completion = profile?.completionPercent ?? 0

  return (
    <div className="mx-auto max-w-3xl px-4 py-8">
      <Link to={`/jobs/${jobId}`} className="text-xs font-semibold text-[var(--cv-muted)] hover:text-emerald-700 dark:text-emerald-400">← Back to job</Link>
      <h1 className="mt-4 text-2xl font-black tracking-tight">Apply: {job.title}</h1>
      <p className="text-sm text-[var(--cv-muted)]">{job.companyName}{job.location ? ` · ${job.location}` : ""}</p>

      <div className="mt-4 rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4 text-sm">
        <div className="flex items-center justify-between gap-3">
          <span className="font-semibold">Career profile completion</span>
          <span className="text-[var(--cv-muted)]">{completion}%</span>
        </div>
        <div className="mt-2 h-2 overflow-hidden rounded-full bg-[var(--cv-surface-2)]">
          <div className="h-full rounded-full bg-gradient-to-r from-emerald-500 to-lime-400" style={{ width: `${completion}%` }} />
        </div>
        {completion < 100 && (
          <p className="mt-2 text-xs text-[var(--cv-muted)]">
            A complete profile improves eligibility matching. <Link to="/career-profile" className="font-semibold text-emerald-700 dark:text-emerald-400">Update profile</Link>
          </p>
        )}
      </div>

      {error && (
        <p role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm text-red-400">{error}</p>
      )}

      <form onSubmit={handleSubmit} className="mt-6 space-y-5">
        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <h2 className="text-sm font-bold">Resume {job.resumeRequired && <span className="text-red-400">*</span>}</h2>
          {resumes.length === 0 ? (
            <p className="mt-2 text-sm text-[var(--cv-muted)]">
              You have no resumes yet. <Link to="/my-resumes" className="font-semibold text-emerald-700 dark:text-emerald-400">Upload a resume</Link>.
            </p>
          ) : (
            <select
              className="cv-input mt-2"
              value={form.resumeId}
              onChange={(event) => setForm((previous) => ({ ...previous, resumeId: event.target.value }))}
            >
              <option value="">Select a resume…</option>
              {resumes.map((resume) => (
                <option key={resume.id} value={resume.id}>
                  {resume.label || resume.originalFileName} ({new Date(resume.createdAt).toLocaleDateString()})
                </option>
              ))}
            </select>
          )}
          <p className="mt-2 text-xs text-[var(--cv-muted)]">Your resume is shared only with authorized reviewers for this job.</p>
        </section>

        <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
          <label htmlFor="cover-letter" className="text-sm font-bold">
            Cover letter {job.coverLetterRequired && <span className="text-red-400">*</span>}
          </label>
          <textarea
            id="cover-letter"
            className="cv-input mt-2 min-h-32"
            value={form.coverLetter}
            onChange={(event) => setForm((previous) => ({ ...previous, coverLetter: event.target.value }))}
            placeholder="Tell the team why you are a good fit…"
          />
        </section>

        {job.customQuestions?.length > 0 && (
          <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
            <h2 className="text-sm font-bold">Application questions</h2>
            <div className="mt-3 space-y-4">
              {job.customQuestions.map((question) => (
                <label key={question} className="block text-sm">
                  <span className="font-medium">{question}</span>
                  <textarea
                    className="cv-input mt-1 min-h-20"
                    value={form.answers[question] || ""}
                    onChange={(event) => setAnswer(question, event.target.value)}
                    required
                  />
                </label>
              ))}
            </div>
          </section>
        )}

        <div className="flex items-center justify-end gap-3">
          <Link to={`/jobs/${jobId}`} className="cv-secondary-btn text-sm">Cancel</Link>
          <button type="submit" disabled={submitting} className="cv-primary-btn text-sm disabled:opacity-60">
            {submitting ? "Submitting…" : "Submit application"}
          </button>
        </div>
      </form>
    </div>
  )
}

export default JobApply
