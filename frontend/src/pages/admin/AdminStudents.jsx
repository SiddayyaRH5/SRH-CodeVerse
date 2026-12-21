import { useCallback, useEffect, useState } from "react"
import ManagementShell from "../../components/management/ManagementShell"
import {
  Banner,
  ConfirmModal,
  EmptyState,
  Modal,
  Panel,
  StatusBadge,
  TableSkeleton,
  formatShortDate,
  getApiErrorMessage,
} from "../../components/management/ui"
import {
  createAdminStudent,
  listAdminStudents,
  updateAdminStudent,
  updateAdminStudentStatus,
} from "../../api/adminApi"

const EMPTY_FORM = { username: "", email: "", fullName: "", phone: "", headline: "", password: "" }

export default function AdminStudents() {
  const [items, setItems] = useState([])
  const [total, setTotal] = useState(0)
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [q, setQ] = useState("")
  const [debouncedQ, setDebouncedQ] = useState("")
  const [statusFilter, setStatusFilter] = useState("ALL")
  const [loading, setLoading] = useState(true)
  const [banner, setBanner] = useState({ tone: "info", message: "" })

  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState(null)
  const [form, setForm] = useState(EMPTY_FORM)
  const [saving, setSaving] = useState(false)

  const [confirmState, setConfirmState] = useState({ open: false, student: null, nextStatus: "" })

  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedQ(q.trim())
      setPage(0)
    }, 250)
    return () => clearTimeout(timer)
  }, [q])

  const load = useCallback(() => {
    setLoading(true)
    listAdminStudents({ status: statusFilter, q: debouncedQ, page, size: 20 })
      .then((res) => {
        setItems(Array.isArray(res.data?.items) ? res.data.items : [])
        setTotal(Number(res.data?.total) || 0)
        setTotalPages(Number(res.data?.totalPages) || 0)
      })
      .catch((err) => setBanner({ tone: "error", message: getApiErrorMessage(err, "Failed to load students") }))
      .finally(() => setLoading(false))
  }, [statusFilter, debouncedQ, page])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    setEditing(null)
    setForm(EMPTY_FORM)
    setModalOpen(true)
  }

  const openEdit = (student) => {
    setEditing(student)
    setForm({
      username: student.username || "",
      email: student.email || "",
      fullName: student.fullName || "",
      phone: student.phone || "",
      headline: student.headline || "",
      password: "",
    })
    setModalOpen(true)
  }

  const handleSave = async (e) => {
    e.preventDefault()
    setSaving(true)
    setBanner({ tone: "info", message: "" })
    try {
      if (editing) {
        await updateAdminStudent(editing.id, {
          email: form.email,
          fullName: form.fullName,
          phone: form.phone,
          headline: form.headline,
        })
        setBanner({ tone: "success", message: `Updated ${editing.username}.` })
      } else {
        await createAdminStudent(form)
        setBanner({ tone: "success", message: `Student ${form.username} created.` })
      }
      setModalOpen(false)
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save student") })
    } finally {
      setSaving(false)
    }
  }

  const confirmStatusChange = async () => {
    const { student, nextStatus } = confirmState
    if (!student) return
    setSaving(true)
    try {
      await updateAdminStudentStatus(student.id, nextStatus)
      setBanner({ tone: "success", message: `${student.username} marked ${nextStatus}.` })
      setConfirmState({ open: false, student: null, nextStatus: "" })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to update student status") })
    } finally {
      setSaving(false)
    }
  }

  return (
    <ManagementShell
      mode="admin"
      title="Students"
      subtitle={`${total} student account${total === 1 ? "" : "s"} in the platform directory.`}
      actions={
        <button
          type="button"
          onClick={openCreate}
          className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
        >
          + Add Student
        </button>
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <Panel>
        <div className="mb-4 flex flex-wrap gap-3 items-center">
          <input
            type="search"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Search username, name, or email..."
            className="cv-input !py-2 flex-1 min-w-[220px]"
          />
          <select
            value={statusFilter}
            onChange={(e) => {
              setPage(0)
              setStatusFilter(e.target.value)
            }}
            className="cv-input !py-2 w-44"
          >
            <option value="ALL">All Statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="SUSPENDED">Suspended</option>
            <option value="DEACTIVATED">Deactivated</option>
          </select>
        </div>

        {loading ? (
          <TableSkeleton rows={6} />
        ) : items.length === 0 ? (
          <EmptyState
            title="No students match your filters"
            description="Try a different search query or add a new student account."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                  <th className="py-2.5 pr-3">Student</th>
                  <th className="py-2.5 pr-3">Email</th>
                  <th className="py-2.5 pr-3">Enrollments</th>
                  <th className="py-2.5 pr-3">Status</th>
                  <th className="py-2.5 pr-3">Joined</th>
                  <th className="py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--cv-border)]">
                {items.map((s) => (
                  <tr key={s.id}>
                    <td className="py-2.5 pr-3">
                      <p className="font-semibold text-[var(--cv-text)]">{s.fullName || s.username}</p>
                      <p className="text-xs text-[var(--cv-muted)]">@{s.username}</p>
                    </td>
                    <td className="py-2.5 pr-3 text-[var(--cv-muted)]">{s.email}</td>
                    <td className="py-2.5 pr-3 text-[var(--cv-text)] tabular-nums">{s.enrolledCourses ?? 0}</td>
                    <td className="py-2.5 pr-3">
                      <StatusBadge value={s.accountStatus} />
                    </td>
                    <td className="py-2.5 pr-3 text-[var(--cv-muted)] whitespace-nowrap">{formatShortDate(s.createdAt)}</td>
                    <td className="py-2.5 text-right whitespace-nowrap space-x-2">
                      <button
                        type="button"
                        onClick={() => openEdit(s)}
                        className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline"
                      >
                        Edit
                      </button>
                      {s.accountStatus === "ACTIVE" ? (
                        <button
                          type="button"
                          onClick={() => setConfirmState({ open: true, student: s, nextStatus: "SUSPENDED" })}
                          className="text-xs font-medium text-red-600 dark:text-red-400 hover:underline"
                        >
                          Suspend
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() => setConfirmState({ open: true, student: s, nextStatus: "ACTIVE" })}
                          className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline"
                        >
                          Activate
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {totalPages > 1 && (
          <div className="mt-4 flex items-center justify-between text-xs text-[var(--cv-muted)]">
            <span>
              Page {page + 1} of {totalPages}
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => p - 1)}
                className="rounded-lg border border-[var(--cv-border)] px-3 py-1.5 disabled:opacity-40"
              >
                Previous
              </button>
              <button
                type="button"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="rounded-lg border border-[var(--cv-border)] px-3 py-1.5 disabled:opacity-40"
              >
                Next
              </button>
            </div>
          </div>
        )}
      </Panel>

      <Modal open={modalOpen} title={editing ? `Edit ${editing.username}` : "Add Student"} onClose={() => setModalOpen(false)}>
        <form onSubmit={handleSave} className="space-y-3 text-sm">
          {!editing && (
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Username</label>
              <input
                required
                value={form.username}
                onChange={(e) => setForm({ ...form, username: e.target.value })}
                className="cv-input !py-2 w-full"
              />
            </div>
          )}
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Email</label>
            <input
              required
              type="email"
              value={form.email}
              onChange={(e) => setForm({ ...form, email: e.target.value })}
              className="cv-input !py-2 w-full"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Full Name</label>
            <input
              value={form.fullName}
              onChange={(e) => setForm({ ...form, fullName: e.target.value })}
              className="cv-input !py-2 w-full"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Phone</label>
            <input
              value={form.phone}
              onChange={(e) => setForm({ ...form, phone: e.target.value })}
              className="cv-input !py-2 w-full"
            />
          </div>
          {!editing && (
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Temporary Password (min 8 chars)</label>
              <input
                required
                minLength={8}
                type="password"
                value={form.password}
                onChange={(e) => setForm({ ...form, password: e.target.value })}
                className="cv-input !py-2 w-full"
              />
            </div>
          )}
          <div className="pt-2 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => setModalOpen(false)}
              className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={saving}
              className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50"
            >
              {saving ? "Saving..." : editing ? "Save Changes" : "Create Student"}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={confirmState.open}
        title={`${confirmState.nextStatus === "SUSPENDED" ? "Suspend" : "Activate"} student`}
        message={
          confirmState.nextStatus === "SUSPENDED"
            ? `Suspend ${confirmState.student?.username}? Active sessions for this account will be revoked immediately.`
            : `Restore access for ${confirmState.student?.username}?`
        }
        confirmLabel={confirmState.nextStatus === "SUSPENDED" ? "Suspend" : "Activate"}
        danger={confirmState.nextStatus === "SUSPENDED"}
        busy={saving}
        onCancel={() => setConfirmState({ open: false, student: null, nextStatus: "" })}
        onConfirm={confirmStatusChange}
      />
    </ManagementShell>
  )
}
