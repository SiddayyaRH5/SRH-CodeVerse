import { useEffect, useState } from "react"
import { Link, useParams } from "react-router-dom"
import { getEligibility, getJob, saveJob } from "../../api/jobApi"
import StatusBadge from "../../components/jobs/StatusBadge"
import { humanize, salaryText } from "../../components/jobs/JobCard"

const OVERALL_STYLES = {
  ELIGIBLE: "border-emerald-500/30 bg-emerald-500/10 text-emerald-700 dark:text-emerald-400",
  POTENTIALLY_ELIGIBLE: "border-amber-500/30 bg-amber-500/10 text-amber-400",
  NOT_ELIGIBLE: "border-red-500/30 bg-red-500/10 text-red-400",
}

function JobDetail() {
  const { jobId } = useParams()
  const [job, setJob] = useState(null)
  const [eligibility, setEligibility] = useState(null)
  const [error, setError] = useState("")
  const [saved, setSaved] = useState(false)
  const [shareMessage, setShareMessage] = useState("")

  useEffect(() => {
    let active = true
    setError("")
    getJob(jobId)
      .then((response) => { if (active) setJob(response.data) })
      .catch((err) => { if (active) setError(err.response?.data?.message || "Could not load this job") })
    getEligibility(jobId)
      .then((response) => { if (active) setEligibility(response.data) })
      .catch(() => { if (active) setEligibility(null) })
    return () => { active = false }
  }, [jobId])

  const handleSave = async () => {
    try {
      await saveJob(jobId)
      setSaved(true)
    } catch {
      setSaved(false)
    }
  }

  const handleShare = async () => {
    try {
      await navigator.clipboard.writeText(window.location.href)
      setShareMessage("Link copied")
    } catch {
      setShareMessage("Copy the URL from your browser")
    }
  }

  if (error) {
    return <p role="alert" className="mx-auto max-w-3xl px-4 py-10 text-red-400">{error}</p>
  }
  if (!job) {
    return <p className="mx-auto max-w-3xl px-4 py-10 text-[var(--cv-muted)]">Loading job…</p>
  }

  return (
    <div className="mx-auto max-w-5xl px-4 py-8">
      <Link to="/jobs" className="text-xs font-semibold text-[var(--cv-muted)] hover:text-emerald-700 dark:text-emerald-400">← Back to jobs</Link>

      <header className="mt-4 flex flex-wrap items-start gap-4 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-6">
        {job.companyLogoUrl ? (
          <img src={job.companyLogoUrl} alt={`${job.companyName} logo`} className="h-16 w-16 rounded-xl border border-[var(--cv-border)] object-contain p-1" />
        ) : (
          <span className="grid h-16 w-16 place-items-center rounded-xl bg-gradient-to-br from-emerald-600 to-lime-400 text-2xl font-black text-white">
            {(job.companyName || "?").slice(0, 1).toUpperCase()}
          </span>
        )}
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-black tracking-tight">{job.title}</h1>
            <StatusBadge status={job.status} />
          </div>
          <p className="mt-1 text-sm text-[var(--cv-muted)]">
            {job.companyName}{job.location ? ` · ${job.location}` : ""} · {humanize(job.employmentType)} · {humanize(job.workArrangement)}
          </p>
        </div>
      </header>

      <div className="mt-6 grid gap-6 lg:grid-cols-[1fr_320px]">
        <div className="space-y-6">
          <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-6">
            <h2 className="text-lg font-bold">Job overview</h2>
            <p className="mt-3 whitespace-pre-line text-sm leading-6 text-[var(--cv-muted)]">{job.description}</p>
            {job.responsibilities && (
              <>
                <h3 className="mt-5 text-sm font-bold">Responsibilities</h3>
                <p className="mt-2 whitespace-pre-line text-sm leading-6 text-[var(--cv-muted)]">{job.responsibilities}</p>
              </>
            )}
          </section>

          <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-6">
            <h2 className="text-lg font-bold">Skills</h2>
            <h3 className="mt-3 text-xs font-semibold uppercase tracking-wide text-[var(--cv-muted)]">Required</h3>
            <div className="mt-2 flex flex-wrap gap-2">
              {job.requiredSkills?.length ? job.requiredSkills.map((skill) => (
                <span key={skill} className="rounded-full border border-emerald-500/25 bg-emerald-500/10 px-2.5 py-1 text-xs font-medium text-emerald-800 dark:text-emerald-300">{skill}</span>
              )) : <span className="text-sm text-[var(--cv-muted)]">No specific skills listed.</span>}
            </div>
            {job.preferredSkills?.length > 0 && (
              <>
                <h3 className="mt-4 text-xs font-semibold uppercase tracking-wide text-[var(--cv-muted)]">Preferred</h3>
                <div className="mt-2 flex flex-wrap gap-2">
                  {job.preferredSkills.map((skill) => (
                    <span key={skill} className="rounded-full border border-emerald-500/25 bg-emerald-500/10 px-2.5 py-1 text-xs font-medium text-emerald-800 dark:text-lime-300">{skill}</span>
                  ))}
                </div>
              </>
            )}
          </section>

          <section className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-6">
            <h2 className="text-lg font-bold">Eligibility</h2>
            {!eligibility && (
              <p className="mt-2 text-sm text-[var(--cv-muted)]">Eligibility details are available to student accounts.</p>
            )}
            {eligibility && (
              <>
                <span className={`mt-3 inline-flex rounded-full border px-3 py-1 text-xs font-bold ${OVERALL_STYLES[eligibility.overall] || ""}`}>
                  {eligibility.overall.replaceAll("_", " ")}
                </span>
                <ul className="mt-3 space-y-2">
                  {eligibility.checks.map((check) => (
                    <li key={check.name} className="flex items-start gap-2 text-sm">
                      <span aria-hidden="true" className={
                        check.status === "PASS" ? "text-emerald-700 dark:text-emerald-400"
                          : check.status === "FAIL" ? "text-red-400" : "text-amber-400"
                      }>
                        {check.status === "PASS" ? "✓" : check.status === "FAIL" ? "✕" : "?"}
                      </span>
                      <span>
                        <b>{check.name}:</b>{" "}
                        <span className="text-[var(--cv-muted)]">{check.message}</span>
                      </span>
                    </li>
                  ))}
                </ul>
              </>
            )}
          </section>
        </div>

        <aside className="space-y-4">
          <div className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
            <dl className="space-y-3 text-sm">
              <div><dt className="text-xs text-[var(--cv-muted)]">Salary</dt><dd className="font-semibold">{salaryText(job)}</dd></div>
              <div><dt className="text-xs text-[var(--cv-muted)]">Experience</dt><dd className="font-semibold">{job.experienceRequirement || "Not specified"}</dd></div>
              <div><dt className="text-xs text-[var(--cv-muted)]">Application deadline</dt><dd className="font-semibold">{job.applicationDeadline ? new Date(job.applicationDeadline).toLocaleString() : "Open until filled"}</dd></div>
              <div><dt className="text-xs text-[var(--cv-muted)]">Resume</dt><dd className="font-semibold">{job.resumeRequired ? "Required" : "Optional"}</dd></div>
              <div><dt className="text-xs text-[var(--cv-muted)]">Cover letter</dt><dd className="font-semibold">{job.coverLetterRequired ? "Required" : "Optional"}</dd></div>
            </dl>
            <Link to={`/jobs/${job.id}/apply`} className="cv-primary-btn mt-5 flex w-full items-center justify-center">
              Apply now
            </Link>
            <button type="button" onClick={handleSave} disabled={saved} className="cv-secondary-btn mt-2 w-full text-sm disabled:opacity-60">
              {saved ? "Saved ✓" : "Save job"}
            </button>
            <button type="button" onClick={handleShare} className="cv-secondary-btn mt-2 w-full text-sm">Share job</button>
            {shareMessage && <p className="mt-2 text-center text-xs text-[var(--cv-muted)]">{shareMessage}</p>}
          </div>

          {(job.eligibleGraduationYears?.length > 0 || job.minCgpa != null || job.eligibleBranches) && (
            <div className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5 text-sm">
              <h3 className="font-bold">Configured criteria</h3>
              <ul className="mt-2 space-y-1 text-[var(--cv-muted)]">
                {job.eligibleGraduationYears?.length > 0 && <li>Graduation years: {job.eligibleGraduationYears.join(", ")}</li>}
                {job.eligibleBranches && <li>Branches: {job.eligibleBranches}</li>}
                {job.minCgpa != null && <li>Minimum CGPA: {job.minCgpa}</li>}
              </ul>
            </div>
          )}
        </aside>
      </div>
    </div>
  )
}

export default JobDetail
