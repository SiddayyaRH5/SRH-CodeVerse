import { X } from "lucide-react"

export function Panel({ title, description, actions, children, className = "" }) {
  return (
    <section
      className={`rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4 sm:p-5 ${className}`}
    >
      {(title || actions) && (
        <div className="flex flex-wrap items-start justify-between gap-2 mb-4">
          <div>
            {title && (
              <h2 className="text-sm font-semibold text-emerald-700 dark:text-emerald-400">
                {title}
              </h2>
            )}
            {description && (
              <p className="text-xs text-[var(--cv-muted)] mt-0.5">{description}</p>
            )}
          </div>
          {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
        </div>
      )}
      {children}
    </section>
  )
}

export function StatCard({ label, value, hint }) {
  return (
    <div className="rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4">
      <p className="text-xs font-medium text-[var(--cv-muted)]">{label}</p>
      <p className="mt-1 text-2xl font-bold text-[var(--cv-text)] tabular-nums">{value}</p>
      {hint && <p className="mt-1 text-xs text-emerald-700 dark:text-emerald-400">{hint}</p>}
    </div>
  )
}

const BADGE_STYLES = {
  ACTIVE: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30",
  PUBLISHED: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30",
  APPROVED: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30",
  ACCEPTED: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30",
  FREE: "bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30",
  PAID: "bg-lime-500/20 text-lime-800 dark:text-lime-300 border-lime-500/40",
  DRAFT: "bg-slate-500/15 text-slate-700 dark:text-slate-300 border-slate-500/30",
  PENDING: "bg-amber-500/15 text-amber-800 dark:text-amber-300 border-amber-500/30",
  PENDING_REVIEW: "bg-amber-500/15 text-amber-800 dark:text-amber-300 border-amber-500/30",
  SUSPENDED: "bg-red-500/15 text-red-700 dark:text-red-300 border-red-500/30",
  REJECTED: "bg-red-500/15 text-red-700 dark:text-red-300 border-red-500/30",
  REVOKED: "bg-red-500/15 text-red-700 dark:text-red-300 border-red-500/30",
  DEACTIVATED: "bg-slate-500/15 text-slate-700 dark:text-slate-300 border-slate-500/30",
  ARCHIVED: "bg-slate-500/15 text-slate-700 dark:text-slate-300 border-slate-500/30",
}

export function StatusBadge({ value }) {
  const key = String(value || "").toUpperCase()
  const cls = BADGE_STYLES[key] || "bg-slate-500/15 text-[var(--cv-text)] border-[var(--cv-border)]"
  return (
    <span className={`inline-flex items-center rounded-md border px-2 py-0.5 text-[11px] font-semibold ${cls}`}>
      {key.replaceAll("_", " ") || "—"}
    </span>
  )
}

export function Banner({ tone = "info", message, onDismiss }) {
  if (!message) return null
  const cls =
    tone === "error"
      ? "border-red-500/40 bg-red-500/10 text-red-700 dark:text-red-300"
      : tone === "success"
      ? "border-emerald-500/40 bg-emerald-500/10 text-emerald-800 dark:text-emerald-300"
      : "border-[var(--cv-border)] bg-[var(--cv-surface)] text-[var(--cv-text)]"
  return (
    <div
      role="status"
      className={`mb-4 flex items-center justify-between gap-3 rounded-xl border px-4 py-2.5 text-sm ${cls}`}
    >
      <span>{message}</span>
      {onDismiss && (
        <button type="button" onClick={onDismiss} className="opacity-70 hover:opacity-100" aria-label="Dismiss message">
          <X className="w-4 h-4" />
        </button>
      )}
    </div>
  )
}

export function EmptyState({ title, description, action }) {
  return (
    <div className="rounded-xl border border-dashed border-[var(--cv-border)] px-6 py-10 text-center">
      <p className="text-sm font-semibold text-[var(--cv-text)]">{title}</p>
      {description && <p className="mt-1 text-xs text-[var(--cv-muted)]">{description}</p>}
      {action && <div className="mt-4">{action}</div>}
    </div>
  )
}

export function TableSkeleton({ rows = 5 }) {
  return (
    <div className="space-y-2 animate-pulse" aria-busy="true" aria-label="Loading">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="h-10 rounded-lg bg-[var(--cv-surface-2)]" />
      ))}
    </div>
  )
}

export function Modal({ open, title, onClose, children, maxWidth = "max-w-lg" }) {
  if (!open) return null
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="fixed inset-0 bg-black/55" onClick={onClose} aria-hidden="true" />
      <div
        role="dialog"
        aria-modal="true"
        aria-label={title}
        className={`relative z-10 w-full ${maxWidth} max-h-[90vh] overflow-y-auto rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5 shadow-xl`}
      >
        <div className="flex items-center justify-between gap-3 mb-4 pb-3 border-b border-[var(--cv-border)]">
          <h3 className="text-base font-bold text-[var(--cv-text)]">{title}</h3>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg text-[var(--cv-muted)] hover:text-[var(--cv-text)] hover:bg-[var(--cv-surface-2)]"
            aria-label="Close modal"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        {children}
      </div>
    </div>
  )
}

export function ConfirmModal({ open, title, message, confirmLabel = "Confirm", danger = false, onCancel, onConfirm, busy = false }) {
  return (
    <Modal open={open} title={title} onClose={onCancel} maxWidth="max-w-md">
      <p className="text-sm text-[var(--cv-muted)] mb-5">{message}</p>
      <div className="flex justify-end gap-2">
        <button
          type="button"
          onClick={onCancel}
          className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm font-medium text-[var(--cv-text)] hover:bg-[var(--cv-surface-2)]"
        >
          Cancel
        </button>
        <button
          type="button"
          disabled={busy}
          onClick={onConfirm}
          className={`rounded-xl px-4 py-2 text-sm font-semibold text-white disabled:opacity-50 ${
            danger ? "bg-red-600 hover:bg-red-700" : "bg-emerald-600 hover:bg-emerald-700"
          }`}
        >
          {busy ? "Working..." : confirmLabel}
        </button>
      </div>
    </Modal>
  )
}

export function getApiErrorMessage(err, fallback = "Something went wrong. Please try again.") {
  return err?.response?.data?.message || err?.response?.data?.error || err?.message || fallback
}

export function formatShortDate(iso) {
  if (!iso) return "—"
  const d = new Date(iso)
  if (Number.isNaN(d.getTime())) return "—"
  return d.toLocaleDateString("en-IN", { day: "2-digit", month: "short", year: "numeric" })
}
