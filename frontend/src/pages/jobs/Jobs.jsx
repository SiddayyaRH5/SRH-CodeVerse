import { useEffect, useState } from "react"
import { listJobs } from "../../api/jobApi"
import JobCard from "../../components/jobs/JobCard"

const EMPLOYMENT_TYPES = ["FULL_TIME", "INTERNSHIP", "CONTRACT", "PART_TIME"]
const ARRANGEMENTS = ["ON_SITE", "HYBRID", "REMOTE"]
const EMPTY_FILTERS = {
  q: "",
  location: "",
  employmentType: "",
  workArrangement: "",
  minExperience: "",
  minSalary: "",
  graduationYear: "",
  sort: "newest",
}

function humanize(value) {
  return value.replaceAll("_", " ").toLowerCase()
}

function Jobs() {
  const [filters, setFilters] = useState(EMPTY_FILTERS)
  const [page, setPage] = useState(0)
  const [result, setResult] = useState({ content: [], totalPages: 0, totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  useEffect(() => {
    let active = true
    setLoading(true)
    setError("")
    const params = Object.fromEntries(
      Object.entries(filters).filter(([, value]) => value !== ""),
    )
    listJobs({ ...params, page, size: 9 })
      .then((response) => {
        if (active) setResult(response.data)
      })
      .catch((err) => {
        if (active) setError(err.response?.data?.message || "Could not load jobs")
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [filters, page])

  const update = (name, value) => {
    setPage(0)
    setFilters((previous) => ({ ...previous, [name]: value }))
  }

  return (
    <div className="mx-auto max-w-6xl px-4 py-8">
      <header className="mb-6">
        <h1 className="text-3xl font-black tracking-tight">
          Find your next <span className="cv-gradient-text">opportunity</span>
        </h1>
        <p className="mt-1 text-sm text-[var(--cv-muted)]">
          Discover jobs and internships from verified postings, check your eligibility and apply securely.
        </p>
      </header>

      <section
        aria-label="Job filters"
        className="mb-6 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4"
      >
            <select
              aria-label="Experience category"
              value={filters.experienceCategory || ""}
              onChange={(event) => {
                setPage(0)
                setFilters((previous) => ({ ...previous, experienceCategory: event.target.value }))
              }}
              className="cv-input"
            >
              <option value="">All experience levels</option>
              <option value="FRESHER">Fresher (0-1 years)</option>
              <option value="JUNIOR">Junior (1-2 years)</option>
            </select>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Search
            <input
              className="cv-input"
              value={filters.q}
              onChange={(event) => update("q", event.target.value)}
              placeholder="Title, company or skill"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Location
            <input
              className="cv-input"
              value={filters.location}
              onChange={(event) => update("location", event.target.value)}
              placeholder="City or remote"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Employment type
            <select
              className="cv-input"
              value={filters.employmentType}
              onChange={(event) => update("employmentType", event.target.value)}
            >
              <option value="">All types</option>
              {EMPLOYMENT_TYPES.map((type) => (
                <option key={type} value={type}>{humanize(type)}</option>
              ))}
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Work arrangement
            <select
              className="cv-input"
              value={filters.workArrangement}
              onChange={(event) => update("workArrangement", event.target.value)}
            >
              <option value="">Any</option>
              {ARRANGEMENTS.map((type) => (
                <option key={type} value={type}>{humanize(type)}</option>
              ))}
            </select>
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Max experience (years)
            <input
              type="number"
              min="0"
              className="cv-input"
              value={filters.minExperience}
              onChange={(event) => update("minExperience", event.target.value)}
            />
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Minimum salary
            <input
              type="number"
              min="0"
              className="cv-input"
              value={filters.minSalary}
              onChange={(event) => update("minSalary", event.target.value)}
            />
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Graduation year
            <input
              type="number"
              className="cv-input"
              value={filters.graduationYear}
              onChange={(event) => update("graduationYear", event.target.value)}
              placeholder="e.g. 2026"
            />
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Sort by
            <select
              className="cv-input"
              value={filters.sort}
              onChange={(event) => update("sort", event.target.value)}
            >
              <option value="newest">Newest</option>
              <option value="deadline">Closing soon</option>
            </select>
          </label>
        </div>
        <div className="mt-3 flex justify-end">
          <button
            type="button"
            className="cv-secondary-btn text-xs"
            onClick={() => { setPage(0); setFilters(EMPTY_FILTERS) }}
          >
            Clear filters
          </button>
        </div>
      </section>

      {loading && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" aria-busy="true">
          {[0, 1, 2, 3, 4, 5].map((index) => (
            <div key={index} className="h-56 animate-pulse rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)]" />
          ))}
        </div>
      )}

      {!loading && error && (
        <p role="alert" className="rounded-xl border border-red-500/20 bg-red-500/10 p-4 text-sm text-red-400">
          {error}
        </p>
      )}

      {!loading && !error && result.content.length === 0 && (
        <div className="rounded-2xl border border-dashed border-[var(--cv-border)] p-10 text-center">
          <p className="text-lg font-semibold">No jobs match your filters</p>
          <p className="mt-1 text-sm text-[var(--cv-muted)]">Try clearing filters or searching a different skill.</p>
        </div>
      )}

      {!loading && !error && result.content.length > 0 && (
        <>
          <p className="mb-3 text-xs text-[var(--cv-muted)]">
            Showing {result.content.length} of {result.totalElements} open roles
          </p>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {result.content.map((job) => (
              <JobCard key={job.id} job={job} />
            ))}
          </div>
          {result.totalPages > 1 && (
            <nav className="mt-6 flex items-center justify-center gap-3" aria-label="Pagination">
              <button
                type="button"
                className="cv-secondary-btn text-xs"
                disabled={page === 0}
                onClick={() => setPage((value) => Math.max(0, value - 1))}
              >
                Previous
              </button>
              <span className="text-xs text-[var(--cv-muted)]">
                Page {page + 1} of {result.totalPages}
              </span>
              <button
                type="button"
                className="cv-secondary-btn text-xs"
                disabled={page + 1 >= result.totalPages}
                onClick={() => setPage((value) => value + 1)}
              >
                Next
              </button>
            </nav>
          )}
        </>
      )}
    </div>
  )
}

export default Jobs
