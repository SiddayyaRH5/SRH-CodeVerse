const STYLES = {
  DRAFT: "border-slate-500/30 bg-slate-500/15 text-slate-400",
  PUBLISHED: "border-emerald-500/30 bg-emerald-500/15 text-emerald-400",
  CLOSED: "border-amber-500/30 bg-amber-500/15 text-amber-400",
  ARCHIVED: "border-zinc-500/30 bg-zinc-500/15 text-zinc-400",
  APPLIED: "border-sky-500/30 bg-sky-500/15 text-sky-400",
  UNDER_REVIEW: "border-indigo-500/30 bg-indigo-500/15 text-indigo-400",
  SHORTLISTED: "border-violet-500/30 bg-violet-500/15 text-violet-400",
  ASSESSMENT: "border-cyan-500/30 bg-cyan-500/15 text-cyan-400",
  INTERVIEW_SCHEDULED: "border-blue-500/30 bg-blue-500/15 text-blue-400",
  SELECTED: "border-emerald-500/30 bg-emerald-500/15 text-emerald-400",
  REJECTED: "border-red-500/30 bg-red-500/15 text-red-400",
  WITHDRAWN: "border-zinc-500/30 bg-zinc-500/15 text-zinc-400",
  SCHEDULED: "border-blue-500/30 bg-blue-500/15 text-blue-400",
  COMPLETED: "border-emerald-500/30 bg-emerald-500/15 text-emerald-400",
  CANCELLED: "border-red-500/30 bg-red-500/15 text-red-400",
  RESCHEDULED: "border-amber-500/30 bg-amber-500/15 text-amber-400",
}

function StatusBadge({ status }) {
  if (!status) return null
  const style = STYLES[status] || "border-slate-500/30 bg-slate-500/15 text-slate-400"
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-[11px] font-semibold uppercase tracking-wide ${style}`}
    >
      {String(status).replaceAll("_", " ")}
    </span>
  )
}

export default StatusBadge
