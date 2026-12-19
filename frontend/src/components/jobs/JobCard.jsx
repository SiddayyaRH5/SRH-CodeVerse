import { Link } from "react-router-dom"

export function salaryText(job) {
  const currency = job.currency || "INR"
  const min = job.salaryMin != null ? Number(job.salaryMin) : null
  const max = job.salaryMax != null ? Number(job.salaryMax) : null
  const fmt = (value) => value.toLocaleString("en-IN", { maximumFractionDigits: 0 })
  if (min != null && max != null) return `${currency} ${fmt(min)} - ${fmt(max)}`
  if (min != null) return `${currency} ${fmt(min)}+`
  if (max != null) return `Up to ${currency} ${fmt(max)}`
  return "Not disclosed"
}

export function humanize(value) {
  if (!value) return ""
  return String(value).replaceAll("_", " ").toLowerCase().replace(/\b\w/g, (c) => c.toUpperCase())
}

function JobCard({ job }) {
  return (
    <article className="flex h-full flex-col rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5 transition hover:border-emerald-400/50 hover:shadow-lg hover:shadow-emerald-500/10">
      <div className="flex items-start gap-3">
        {job.companyLogoUrl ? (
          <img
            src={job.companyLogoUrl}
            alt={`${job.companyName} logo`}
            className="h-11 w-11 rounded-xl border border-[var(--cv-border)] object-contain p-1"
          />
        ) : (
          <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-gradient-to-br from-emerald-600 to-lime-400 font-black text-white">
            {(job.companyName || "?").slice(0, 1).toUpperCase()}
          </span>
        )}
        <div className="min-w-0 flex-1">
          <h3 className="truncate text-base font-bold">
            <Link to={`/jobs/${job.id}`} className="transition hover:text-emerald-400">
              {job.title}
            </Link>
          </h3>
          <p className="truncate text-sm text-[var(--cv-muted)]">
            {job.companyName}
            {job.location ? ` · ${job.location}` : ""}
          </p>
        </div>
      </div>

      {job.requiredSkills?.length > 0 && (
        <div className="mt-3 flex flex-wrap gap-1.5">
          {job.requiredSkills.slice(0, 5).map((skill) => (
            <span
              key={skill}
              className="rounded-full border border-emerald-500/25 bg-emerald-500/10 px-2 py-0.5 text-[11px] font-medium text-emerald-300"
            >
              {skill}
            </span>
          ))}
        </div>
      )}

      <dl className="mt-3 grid grid-cols-2 gap-x-3 gap-y-1.5 text-xs text-[var(--cv-muted)]">
        <div><dt className="sr-only">Employment type</dt><dd>{humanize(job.employmentType) || "Type not set"}</dd></div>
        <div><dt className="sr-only">Work arrangement</dt><dd>{humanize(job.workArrangement) || "Arrangement not set"}</dd></div>
        <div className="col-span-2"><dt className="sr-only">Experience</dt><dd>{job.experienceRequirement || "Experience not specified"}</dd></div>
        <div className="col-span-2"><dt className="sr-only">Salary</dt><dd>{salaryText(job)}</dd></div>
      </dl>

      <div className="mt-4 flex items-center justify-between border-t border-[var(--cv-border)] pt-3 text-xs">
        <span className="text-[var(--cv-muted)]">
          {job.applicationDeadline
            ? `Apply by ${new Date(job.applicationDeadline).toLocaleDateString()}`
            : "Open until filled"}
        </span>
        <Link to={`/jobs/${job.id}`} className="font-semibold text-emerald-400 transition hover:text-lime-400">
          View job →
        </Link>
      </div>
    </article>
  )
}

export default JobCard
