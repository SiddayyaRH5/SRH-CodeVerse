
import { useEffect, useMemo, useState } from "react"
import { Link, useSearchParams } from "react-router-dom"
import { getProblems } from "../../api/problemApi"
import DifficultyBadge from "../../components/common/DifficultyBadge"
import CustomSelect from "../../components/common/CustomSelect"
import { Search } from "lucide-react"
import { useAuth } from "../../context/AuthContext"
import { isBookmarked, toggleBookmark } from "../../utils/srhStudy"
import { useDebouncedValue } from "../../hooks/useDebouncedValue"
import { paginateItems } from "../../utils/pagination"

const difficulties = ["EASY", "MEDIUM", "HARD"]
const PROBLEMS_PAGE_SIZE = 20

const difficultyStyles = {
  EASY: {
    active: "border-emerald-400/70 bg-emerald-500/10 ring-1 ring-emerald-400/40",
    text: "text-emerald-700 dark:text-emerald-400",
  },
  MEDIUM: {
    active: "border-amber-400/70 bg-amber-500/10 ring-1 ring-amber-400/40",
    text: "text-amber-400",
  },
  HARD: {
    active: "border-rose-400/70 bg-rose-500/10 ring-1 ring-rose-400/40",
    text: "text-rose-400",
  },
}

const normaliseDifficulty = (value) => {
  const difficulty = String(value || "").toUpperCase()
  return difficulties.includes(difficulty) ? difficulty : "ALL"
}

function Problems() {
  const [searchParams, setSearchParams] = useSearchParams()
  const difficultyFromUrl = normaliseDifficulty(searchParams.get("difficulty"))
  const [problems, setProblems] = useState([])
  const [error, setError] = useState("")
  const [loading, setLoading] = useState(true)
  const [difficultyFilter, setDifficultyFilter] = useState(difficultyFromUrl)
  const [statusFilter, setStatusFilter] = useState("ALL")
  const [topicFilter, setTopicFilter] = useState("ALL")
  const [searchQuery, setSearchQuery] = useState("")
  const debouncedSearchQuery = useDebouncedValue(searchQuery, 350)
  const [searchSuggestions, setSearchSuggestions] = useState([])
  const [isSearching, setIsSearching] = useState(false)
  const [page, setPage] = useState(0)
  const { user } = useAuth()

  useEffect(() => {
    const controller = new AbortController()
    let active = true
    setLoading(true)
    setError("")

    getProblems({ signal: controller.signal })
      .then((res) => res.data)
      .then((data) => {
        if (active) setProblems(Array.isArray(data) ? data : [])
      })
      .catch((err) => {
        if (!active || err?.code === "ERR_CANCELED" || err?.name === "CanceledError" || err?.name === "AbortError") {
          return
        }
        setError(
          err.response?.data?.message || "Failed to load problems."
        )
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [user?.username])

  useEffect(() => {
    setDifficultyFilter(difficultyFromUrl)
  }, [difficultyFromUrl])

  useEffect(() => {
    const trimmed = debouncedSearchQuery.trim().toLowerCase()
    if (trimmed.length < 2) {
      setSearchSuggestions([])
      setIsSearching(false)
      return
    }

    const suggestions = problems
      .filter(
        (p) =>
          String(p.title || "").toLowerCase().includes(trimmed) ||
          String(p.topic || "").toLowerCase().includes(trimmed) ||
          String(p.problemNumber ?? p.id ?? "").includes(trimmed)
      )
      .slice(0, 5)
      .map((p) => ({
        label: p.title || `Problem #${p.problemNumber ?? p.id}`,
        value: p.id,
        difficulty: p.difficulty,
      }))
    setSearchSuggestions(suggestions)
    setIsSearching(suggestions.length > 0)
  }, [debouncedSearchQuery, problems])

  const topics = useMemo(
    () => [
      "ALL",
      ...Array.from(
        new Set(problems.map((problem) => problem.topic).filter(Boolean))
      ).sort((a, b) => a.localeCompare(b)),
    ],
    [problems]
  )

  const filteredByOtherFilters = useMemo(() => {
    const search = debouncedSearchQuery.trim().toLowerCase()

    return problems
      .slice()
      .sort((a, b) => Number(a.id) - Number(b.id))
      .map((problem, index) => ({
        ...problem,
        problemNumber: index + 1,
      }))
      .filter((problem) => {
        const matchesSearch =
          !search ||
          String(problem.problemNumber).includes(search) ||
          String(problem.title || "").toLowerCase().includes(search)

        const matchesStatus =
          statusFilter === "ALL" ||
          (statusFilter === "SOLVED"
            ? Boolean(problem.solved)
            : !problem.solved)

        const matchesTopic =
          topicFilter === "ALL" || problem.topic === topicFilter

        return (
          matchesSearch &&
          matchesStatus &&
          matchesTopic
        )
      })
  }, [problems, debouncedSearchQuery, statusFilter, topicFilter])

  const filtered = useMemo(
    () =>
      filteredByOtherFilters.filter(
        (problem) =>
          difficultyFilter === "ALL" ||
          String(problem.difficulty || "").toUpperCase() === difficultyFilter
      ),
    [filteredByOtherFilters, difficultyFilter]
  )

  useEffect(() => {
    setPage(0)
  }, [debouncedSearchQuery, difficultyFilter, statusFilter, topicFilter])

  const paginatedProblems = useMemo(
    () => paginateItems(filtered, page, PROBLEMS_PAGE_SIZE),
    [filtered, page]
  )

  const difficultyCounts = useMemo(
    () =>
      difficulties.reduce(
        (counts, difficulty) => ({
          ...counts,
          [difficulty]: filteredByOtherFilters.filter(
            (problem) =>
              String(problem.difficulty || "").toUpperCase() === difficulty
          ).length,
        }),
        {}
      ),
    [filteredByOtherFilters]
  )

  const solvedCount = problems.filter((problem) => problem.solved).length

  const setDifficulty = (difficulty) => {
    const nextDifficulty =
      difficulty === "ALL" || difficultyFilter === difficulty
        ? "ALL"
        : difficulty

    setDifficultyFilter(nextDifficulty)
    const nextSearchParams = new URLSearchParams(searchParams)
    if (nextDifficulty === "ALL") {
      nextSearchParams.delete("difficulty")
    } else {
      nextSearchParams.set("difficulty", nextDifficulty)
    }
    setSearchParams(nextSearchParams, { replace: true })
  }

  const resetFilters = () => {
    setDifficulty("ALL")
    setStatusFilter("ALL")
    setTopicFilter("ALL")
    setSearchQuery("")
  }

  const filterButton = (active) =>
    `shrink-0 rounded-full border px-3.5 py-2 text-sm font-semibold transition ${
      active
        ? "border-emerald-500 bg-emerald-500 text-white shadow-sm shadow-emerald-500/20"
        : "border-[var(--color-border)] bg-[var(--color-bg-secondary)] text-[var(--color-text-secondary)] hover:border-emerald-500/50 hover:text-[var(--color-text-primary)]"
    }`

  if (loading) {
    return (
      <main className="cv-premium-page mx-auto w-full max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        <div className="animate-pulse">
          <div className="h-3 w-40 rounded bg-slate-700/50" />
          <div className="mt-4 h-10 w-72 rounded bg-slate-700/50" />
          <div className="mt-3 h-4 w-96 max-w-full rounded bg-slate-700/30" />
          <div className="mt-8 h-28 rounded-2xl bg-slate-700/20" />
          <div className="mt-5 space-y-3">
            {[1, 2, 3, 4, 5].map((item) => (
              <div
                key={item}
                className="h-20 rounded-xl bg-slate-700/20"
              />
            ))}
          </div>
        </div>
      </main>
    )
  }

  if (error) {
    return (
      <main className="cv-premium-page mx-auto w-full max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
        <div
          role="alert"
          className="rounded-2xl border border-red-500/30 bg-red-500/10 p-6 text-sm text-red-400"
        >
          <h1 className="text-lg font-bold">Unable to load problems</h1>
          <p className="mt-2">{error}</p>
          <button
            type="button"
            onClick={() => window.location.reload()}
            className="mt-4 rounded-xl border border-red-500/30 px-4 py-2 font-semibold hover:bg-red-500/10"
          >
            Try again
          </button>
        </div>
      </main>
    )
  }

  return (
    <main className="cv-premium-page mx-auto w-full max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
      {/* Page heading */}
      <header className="cv-workspace-hero mb-8">
        <p className="text-sm font-bold uppercase tracking-[0.22em] text-emerald-700 dark:text-emerald-400">
          PRACTICE • IMPROVE • MASTER
        </p>

        <div className="mt-3 flex flex-col justify-between gap-5 sm:flex-row sm:items-end">
          <div>
            <h1 className="text-3xl font-black tracking-tight sm:text-4xl">
              Problem Library
            </h1>
            <p className="mt-3 max-w-2xl text-sm leading-6 text-[var(--color-text-secondary)]">
              Find your next challenge, practise consistently, and track the
              problems you have solved.
            </p>
          </div>

          <div className="grid grid-cols-2 gap-3 sm:min-w-[230px]">
            <div className="rounded-xl border border-[var(--color-border)] bg-[var(--color-bg-secondary)] p-4">
              <p className="text-sm text-[var(--color-text-secondary)]">
                Total problems
              </p>
              <p className="mt-1 text-2xl font-black">{problems.length}</p>
            </div>
            <div className="rounded-xl border border-emerald-500/20 bg-emerald-500/5 p-4">
              <p className="text-sm text-[var(--color-text-secondary)]">
                Solved
              </p>
              <p className="mt-1 text-2xl font-black text-emerald-700 dark:text-emerald-400">
                {solvedCount}
              </p>
            </div>
          </div>
        </div>
      </header>

      <section
        aria-label="Filter problems by difficulty"
        className="cv-workspace-filter mb-6 grid gap-3 sm:grid-cols-3"
      >
        {difficulties.map((difficulty) => {
          const active = difficultyFilter === difficulty
          const count = difficultyCounts[difficulty] || 0

          return (
            <button
              key={difficulty}
              type="button"
              aria-pressed={active}
              onClick={() => setDifficulty(difficulty)}
              className={`rounded-2xl border p-5 text-left transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-emerald-500 ${
                active
                  ? difficultyStyles[difficulty].active
                  : "border-[var(--color-border)] bg-[var(--color-bg-secondary)] hover:border-emerald-500/50 hover:bg-[var(--color-bg-tertiary)]"
              }`}
            >
              <div className="flex items-center justify-between gap-3">
                <span
                  className={`text-sm font-black ${difficultyStyles[difficulty].text}`}
                >
                  {difficulty.charAt(0) + difficulty.slice(1).toLowerCase()}
                </span>
                {active && (
                  <span className="rounded-full bg-white/10 px-2 py-1 text-sm font-bold uppercase tracking-wide text-[var(--color-text-primary)]">
                    Selected
                  </span>
                )}
              </div>
              <p className="mt-2 text-2xl font-black text-[var(--color-text-primary)]">
                {count}
              </p>
              <p className="mt-1 text-sm text-[var(--color-text-secondary)]">
                {count === 1 ? "problem" : "problems"}
                {active ? " shown — click to show all" : " available"}
              </p>
            </button>
          )
        })}
      </section>

      {/* Search and filters */}
      <section className="cv-workspace-filter cv-compact-filters mb-6 rounded-2xl border border-[var(--color-border)] bg-[var(--color-bg-secondary)] p-4 sm:p-5">
        <label
          htmlFor="problem-search"
          className="mb-2 block text-sm font-semibold text-[var(--color-text-secondary)]"
        >
          SEARCH PROBLEMS
        </label>

        <div className="relative">
          <span className="pointer-events-none absolute left-3.5 top-1/2 -translate-y-1/2 text-[var(--color-text-secondary)]">
            <Search size={15} strokeWidth={2} aria-hidden="true" />
          </span>
          <input
            id="problem-search"
            type="search"
            value={searchQuery}
            onChange={(event) => setSearchQuery(event.target.value)}
            placeholder="Search by problem name or number..."
            className="w-full rounded-xl border border-[var(--color-border)] bg-[var(--color-bg-tertiary)] py-3 pl-11 pr-4 text-sm text-[var(--color-text-primary)] outline-none transition placeholder:text-[var(--color-text-secondary)] focus:border-emerald-500 focus:ring-2 focus:ring-emerald-500/20"
          />
        </div>

        {isSearching && searchSuggestions.length > 0 && (
          <div
            className="mt-2 rounded-xl border border-emerald-500/20 bg-emerald-500/5 p-3 max-h-40 overflow-y-auto text-sm"
          >
            {searchSuggestions.map((s) => (
              <div
                key={s.value}
                onClick={() => {
                  setSearchQuery(s.label)
                  setSearchSuggestions([])
                  setIsSearching(false)
                }}
                className="cursor-pointer px-3 py-2 rounded hover:bg-emerald-500/20 transition"
              >
                <span className="font-medium">{s.label}</span>
                {s.difficulty && (
                  <DifficultyBadge difficulty={s.difficulty} />
                )}
              </div>
            ))}
          </div>
        )}

        <div className="mt-5">
          <p className="mb-2.5 text-sm font-semibold text-[var(--color-text-secondary)]">
            DIFFICULTY
          </p>
          <div className="flex flex-wrap gap-2">
            {["ALL", ...difficulties].map((difficulty) => (
              <button
                key={difficulty}
                type="button"
                aria-pressed={difficultyFilter === difficulty}
                onClick={() => setDifficulty(difficulty)}
                className={filterButton(difficultyFilter === difficulty)}
              >
                {difficulty === "ALL" ? "All difficulties" : difficulty}
              </button>
            ))}
          </div>
        </div>

        <div className="mt-5 grid grid-cols-1 gap-5 md:grid-cols-2">
          <div>
            <p className="mb-2.5 text-sm font-semibold text-[var(--color-text-secondary)]">
              STATUS
            </p>
            <div className="flex flex-wrap gap-2">
              {["ALL", "SOLVED", "UNSOLVED"].map((status) => (
                <button
                  key={status}
                  type="button"
                  aria-pressed={statusFilter === status}
                  onClick={() => setStatusFilter(status)}
                  className={filterButton(statusFilter === status)}
                >
                  {status === "ALL"
                    ? "All status"
                    : status === "SOLVED"
                      ? "✓ Solved"
                      : "Unsolved"}
                </button>
              ))}
            </div>
          </div>

          <div>
            <label
              htmlFor="problem-topic"
              className="mb-2.5 block text-sm font-semibold text-[var(--color-text-secondary)]"
            >
              TOPIC
            </label>
            <CustomSelect
              label="Problem topic"
              value={topicFilter}
              onChange={setTopicFilter}
              options={topics.map((topic) => ({
                value: topic,
                label: topic === "ALL" ? "All topics" : topic,
              }))}
              className="w-full"
            />
          </div>
        </div>

        <div className="mt-5 flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border)] pt-4">
          <p className="text-sm text-[var(--color-text-secondary)]">
            Showing <strong>{filtered.length}</strong> of {problems.length} problems
          </p>

          {(searchQuery ||
            difficultyFilter !== "ALL" ||
            statusFilter !== "ALL" ||
            topicFilter !== "ALL") && (
            <button
              type="button"
              onClick={resetFilters}
              className="text-sm font-semibold text-emerald-700 dark:text-emerald-400 hover:text-emerald-800 dark:hover:text-emerald-300"
            >
              Clear all filters ✕
            </button>
          )}
        </div>
      </section>

      {/* Problem results */}
      {filtered.length === 0 ? (
        <section className="rounded-2xl border border-[var(--color-border)] bg-[var(--color-bg-secondary)] px-6 py-16 text-center">
          <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-emerald-500/10 text-2xl">
            🔎
          </div>
          <h2 className="mt-4 text-lg font-bold">No problems found</h2>
          <p className="mt-2 text-sm text-[var(--color-text-secondary)]">
            Try another search or adjust your filters.
          </p>
          <button
            type="button"
            onClick={resetFilters}
            className="mt-5 rounded-xl bg-emerald-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-emerald-500"
          >
            Clear filters
          </button>
        </section>
      ) : (
        <section className="overflow-hidden rounded-2xl border border-[var(--color-border)] bg-[var(--color-bg-secondary)]">
          <div className="hidden grid-cols-[minmax(0,1fr)_100px_100px_44px] items-center gap-4 border-b border-[var(--color-border)] px-5 py-3 text-sm font-bold uppercase tracking-wider text-[var(--color-text-secondary)] md:grid">
            <span>Problem</span>
            <span>Difficulty</span>
            <span>Time</span>
            <span className="text-center">Save</span>
          </div>

          <div className="cv-problem-list divide-y divide-[var(--color-border)]">
            {paginatedProblems.items.map((problem) => {
              const bookmarked = isBookmarked(problem.id)

              return (
                <div
                  key={problem.id}
                  className="cv-problem-row flex min-w-0 items-start gap-3 px-4 py-4 transition hover:bg-[var(--color-bg-tertiary)] sm:px-5 md:items-center md:gap-4"
                >
                  <Link
                    to={`/problems/${problem.id}`}
                    className="flex min-w-0 flex-1 items-start gap-3 rounded-lg outline-none focus-visible:ring-2 focus-visible:ring-emerald-500 md:items-center"
                  >
                    <span
                      className={`mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-sm font-bold md:mt-0 ${
                        problem.solved
                          ? "bg-emerald-500/10 text-emerald-700 dark:text-emerald-400"
                          : "bg-[var(--color-bg-tertiary)] text-[var(--color-text-secondary)]"
                      }`}
                    >
                      {problem.solved ? "✓" : problem.problemNumber}
                    </span>

                    <div className="min-w-0 flex-1">
                      <h2 className="break-words text-sm font-semibold text-[var(--color-text-primary)] transition hover:text-emerald-700 dark:text-emerald-400 sm:text-base">
                        {problem.title}
                      </h2>
                      <p className="mt-1 text-sm text-[var(--color-text-secondary)]">
                        {problem.topic || "General"}
                        {problem.solved ? " · Solved" : ""}
                      </p>
                    </div>
                  </Link>

                  <div className="flex shrink-0 flex-col items-end gap-2 md:contents">
                    <div className="md:justify-self-start">
                      <DifficultyBadge difficulty={problem.difficulty} />
                    </div>

                    <span className="whitespace-nowrap text-sm text-[var(--color-text-secondary)] md:justify-self-start">
                      {problem.estimatedTimeMinutes
                        ? `${problem.estimatedTimeMinutes} min`
                        : "—"}
                    </span>
                  </div>

                  <button
                    type="button"
                    onClick={() => {
                      toggleBookmark(problem)
                      setProblems((current) => [...current])
                    }}
                    className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-lg text-xl transition hover:bg-emerald-500/10 ${
                      bookmarked
                        ? "text-emerald-700 dark:text-emerald-400"
                        : "text-[var(--color-text-secondary)] hover:text-emerald-700 dark:text-emerald-400"
                    }`}
                    title={bookmarked ? "Remove bookmark" : "Bookmark problem"}
                    aria-label={
                      bookmarked ? "Remove bookmark" : "Bookmark problem"
                    }
                    aria-pressed={bookmarked}
                  >
                    {bookmarked ? "★" : "☆"}
                  </button>
                </div>
              )
            })}
          </div>
          {paginatedProblems.totalPages > 1 && (
            <nav
              aria-label="Problem pagination"
              className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--color-border)] px-5 py-4"
            >
              <p className="text-sm text-[var(--color-text-secondary)]">
                Page <strong>{paginatedProblems.page + 1}</strong> of {paginatedProblems.totalPages} ({paginatedProblems.total} problems)
              </p>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                  disabled={paginatedProblems.page <= 0}
                  className="rounded-lg border border-[var(--color-border)] px-3.5 py-2 text-sm font-semibold text-[var(--color-text-primary)] transition hover:bg-[var(--color-bg-tertiary)] disabled:opacity-50"
                >
                  Previous
                </button>
                <button
                  type="button"
                  onClick={() => setPage((p) => Math.min(paginatedProblems.totalPages - 1, p + 1))}
                  disabled={paginatedProblems.page + 1 >= paginatedProblems.totalPages}
                  className="rounded-lg border border-[var(--color-border)] px-3.5 py-2 text-sm font-semibold text-[var(--color-text-primary)] transition hover:bg-[var(--color-bg-tertiary)] disabled:opacity-50"
                >
                  Next
                </button>
              </div>
            </nav>
          )}
        </section>
      )}
    </main>
  )
}

export default Problems
