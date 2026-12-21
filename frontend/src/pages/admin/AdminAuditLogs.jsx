import { useCallback, useEffect, useState } from "react"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, EmptyState, Panel, TableSkeleton, formatShortDate, getApiErrorMessage } from "../../components/management/ui"
import { listAuditLogs } from "../../api/adminApi"

export default function AdminAuditLogs() {
  const [items, setItems] = useState([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [total, setTotal] = useState(0)
  const [action, setAction] = useState("")
  const [q, setQ] = useState("")
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState("")

  const load = useCallback(() => {
    setLoading(true)
    setError("")
    listAuditLogs({ action: action.trim(), q: q.trim(), page, size: 25 })
      .then((res) => {
        setItems(Array.isArray(res.data?.items) ? res.data.items : [])
        setTotal(Number(res.data?.total) || 0)
        setTotalPages(Number(res.data?.totalPages) || 0)
      })
      .catch((err) => setError(getApiErrorMessage(err, "Unable to load audit logs")))
      .finally(() => setLoading(false))
  }, [action, q, page])

  useEffect(() => {
    load()
  }, [load])

  return (
    <ManagementShell
      mode="admin"
      title="Audit Logs"
      subtitle={`${total} recorded administrative and security event${total === 1 ? "" : "s"}.`}
    >
      <Banner tone="error" message={error} onDismiss={() => setError("")} />
      <Panel>
        <div className="mb-4 flex flex-wrap gap-3">
          <input
            type="search"
            value={q}
            onChange={(e) => {
              setPage(0)
              setQ(e.target.value)
            }}
            placeholder="Search actor, target, or details..."
            className="cv-input !py-2 flex-1 min-w-[220px]"
          />
          <input
            type="text"
            value={action}
            onChange={(e) => {
              setPage(0)
              setAction(e.target.value)
            }}
            placeholder="Exact action (optional)"
            className="cv-input !py-2 w-60"
          />
        </div>

        {loading ? (
          <TableSkeleton rows={8} />
        ) : items.length === 0 ? (
          <EmptyState title="No audit events match your filters" />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                  <th className="py-2 pr-3">Action</th>
                  <th className="py-2 pr-3">Actor</th>
                  <th className="py-2 pr-3">Target</th>
                  <th className="py-2 pr-3">Details</th>
                  <th className="py-2">Date</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--cv-border)]">
                {items.map((log) => (
                  <tr key={log.id}>
                    <td className="py-2 pr-3 font-mono text-xs font-semibold text-emerald-700 dark:text-emerald-400 whitespace-nowrap">{log.action}</td>
                    <td className="py-2 pr-3 text-[var(--cv-text)]">{log.actor || "—"}</td>
                    <td className="py-2 pr-3 text-[var(--cv-muted)] max-w-[180px] truncate">{log.target || "—"}</td>
                    <td className="py-2 pr-3 text-xs text-[var(--cv-muted)] max-w-[280px] truncate">{log.details || "—"}</td>
                    <td className="py-2 text-xs text-[var(--cv-muted)] whitespace-nowrap">{formatShortDate(log.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {totalPages > 1 && (
          <div className="mt-4 flex items-center justify-between text-xs text-[var(--cv-muted)]">
            <span>Page {page + 1} of {totalPages}</span>
            <div className="flex gap-2">
              <button type="button" disabled={page === 0} onClick={() => setPage((p) => p - 1)} className="rounded-lg border border-[var(--cv-border)] px-3 py-1.5 disabled:opacity-40">Previous</button>
              <button type="button" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)} className="rounded-lg border border-[var(--cv-border)] px-3 py-1.5 disabled:opacity-40">Next</button>
            </div>
          </div>
        )}
      </Panel>
    </ManagementShell>
  )
}
