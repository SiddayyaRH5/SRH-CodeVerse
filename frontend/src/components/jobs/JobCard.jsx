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

/**
 * Returns the original URL only when it is a well-formed HTTP(S) URL.
 * Rejects javascript:, data:, file: and malformed values.
 */
export function safeHttpUrl(value) {
  if (typeof value !== "string") return null
  const trimmed = value.trim()
  if (!trimmed) return null
  try {
    const url = new URL(trimmed)
    return url.protocol === "http:" || url.protocol === "https:" ? trimmed : null
  } catch {
    return null
  }
}

function JobCard({ job }) {
  return (
    <article className="flex h-full flex-col rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5 transition hover:border-emerald-400/50 hover:shadow-lg hover:shadow-emerald-500/10">
      <div className="flex items-start gap-3">
        {job.companyLogoUrl ? (
          <img
            src={job.companyLogoUrl}
            alt={`${job.companyName} logo`}
            width={44}
            height={44}
            loading="lazy"
            decoding="async"
            className="h-11 w-11 rounded-xl border border-[var(--cv-border)] object-contain p-1"
          />
        ) : (
          <span className="grid h-11 w-11 shrink-0 place-items-center rounded-xl bg-gradient-to-br from-emerald-600 to-lime-400 font-black text-white">
            {(job.companyName || "?").slice(0, 1).toUpperCase()}
          </span>
        )}
        <div className="min-w-0 flex-1">
          <h3 className="truncate text-base font-bold">
            <Link to={`/jobs/${job.id}`} className="transition hover:text-emerald-700 dark:text-emerald-400">
              {job.title}
            </Link>
          </h3>
              <span className="mt-1 inline-block rounded-full bg-emerald-500/15 px-2 py-0.5 text-[10px] font-bold text-emerald-800 dark:text-emerald-300">
                {categoryLabel(job.experienceCategory)}
              </span>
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
              className="rounded-full border border-emerald-500/25 bg-emerald-500/10 px-2 py-0.5 text-[11px] font-medium text-emerald-800 dark:text-emerald-300"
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
        <div className="flex items-center gap-3">
          <Link to={`/jobs/${job.id}`} className="font-semibold text-emerald-700 dark:text-emerald-400 transition hover:text-emerald-700 dark:text-lime-300">
            View job →
          </Link>
          {safeHttpUrl(job.applyUrl) && (
            <a
              href={safeHttpUrl(job.applyUrl)}
              target="_blank"
              rel="noopener noreferrer"
              className="rounded-lg bg-emerald-600 px-3 py-1 font-semibold text-white transition hover:bg-emerald-500"
            >
              Apply ↗
            </a>
          )}
        </div>
      </div>
    </article>
  )
}

function categoryLabel(value) {
  if (value === "FRESHER") return "Fresher (0-1 years)"
  if (value === "JUNIOR") return "Junior (1-2 years)"
  if (value === "EXPERIENCED") return "Experienced"
  return "Experience not specified"
}

export default JobCard
