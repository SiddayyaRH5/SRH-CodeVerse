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
  assignTrainerToCourse,
  createAdminTrainer,
  createTrainerInvitation,
  listAdminCourses,
  listAdminTrainers,
  listTrainerInvitations,
  removeTrainerFromCourse,
  revokeTrainerInvitation,
  updateAdminTrainer,
  updateAdminTrainerStatus,
  updateTrainerPermissions,
} from "../../api/adminApi"

const EMPTY_FORM = { username: "", email: "", fullName: "", phone: "", headline: "", password: "" }
const PERM_LABELS = [
  { key: "canCreateCourses", label: "Create new courses" },
  { key: "canPublishDirectly", label: "Publish courses directly (bypass approval)" },
  { key: "canManageJobs", label: "Manage job postings" },
  { key: "canManageAnnouncements", label: "Post course announcements" },
  { key: "canManageCohorts", label: "Manage cohorts & rosters" },
  { key: "canExportStudents", label: "Export student CSVs" },
]

export default function AdminTrainers() {
  const [tab, setTab] = useState("trainers")
  const [trainers, setTrainers] = useState([])
  const [invitations, setInvitations] = useState([])
  const [courses, setCourses] = useState([])
  const [q, setQ] = useState("")
  const [debouncedQ, setDebouncedQ] = useState("")
  const [statusFilter, setStatusFilter] = useState("ALL")
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })

  const [trainerModal, setTrainerModal] = useState(false)
  const [editing, setEditing] = useState(null)
  const [form, setForm] = useState(EMPTY_FORM)

  const [permTrainer, setPermTrainer] = useState(null)
  const [perms, setPerms] = useState({})

  const [assignTrainer, setAssignTrainer] = useState(null)
  const [selectedSlug, setSelectedSlug] = useState("")

  const [inviteModal, setInviteModal] = useState(false)
  const [inviteForm, setInviteForm] = useState({ email: "", fullName: "", note: "", expiresInDays: 7 })
  const [createdToken, setCreatedToken] = useState("")

  const [confirmState, setConfirmState] = useState({ open: false, trainer: null, nextStatus: "" })

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedQ(q.trim()), 250)
    return () => clearTimeout(timer)
  }, [q])

  const load = useCallback(() => {
    setLoading(true)
    Promise.all([
      listAdminTrainers({ status: statusFilter, q: debouncedQ, page: 0, size: 100 }),
      listTrainerInvitations(),
      listAdminCourses({ status: "ALL", page: 0, size: 100 }),
    ])
      .then(([trRes, invRes, cRes]) => {
        setTrainers(Array.isArray(trRes.data?.items) ? trRes.data.items : [])
        setInvitations(Array.isArray(invRes.data) ? invRes.data : [])
        setCourses(Array.isArray(cRes.data?.items) ? cRes.data.items : [])
      })
      .catch((err) => setBanner({ tone: "error", message: getApiErrorMessage(err, "Failed to load trainers") }))
      .finally(() => setLoading(false))
  }, [statusFilter, debouncedQ])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    setEditing(null)
    setForm(EMPTY_FORM)
    setTrainerModal(true)
  }

  const openEdit = (t) => {
    setEditing(t)
    setForm({
      username: t.username || "",
      email: t.email || "",
      fullName: t.fullName || "",
      phone: t.phone || "",
      headline: t.headline || "",
      password: "",
    })
    setTrainerModal(true)
  }

  const saveTrainer = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      if (editing) {
        await updateAdminTrainer(editing.id, {
          email: form.email,
          fullName: form.fullName,
          phone: form.phone,
          headline: form.headline,
        })
        setBanner({ tone: "success", message: `Updated trainer ${editing.username}.` })
      } else {
        await createAdminTrainer(form)
        setBanner({ tone: "success", message: `Created trainer ${form.username}.` })
      }
      setTrainerModal(false)
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save trainer") })
    } finally {
      setSaving(false)
    }
  }

  const openPermissions = (t) => {
    setPermTrainer(t)
    setPerms({ ...(t.permissions || {}) })
  }

  const savePermissions = async () => {
    if (!permTrainer) return
    setSaving(true)
    try {
      await updateTrainerPermissions(permTrainer.id, perms)
      setBanner({ tone: "success", message: `Saved permissions for ${permTrainer.username}.` })
      setPermTrainer(null)
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save permissions") })
    } finally {
      setSaving(false)
    }
  }

  const handleAssignCourse = async () => {
    if (!assignTrainer || !selectedSlug) return
    setSaving(true)
    try {
      await assignTrainerToCourse(selectedSlug, assignTrainer.id)
      setBanner({ tone: "success", message: `Assigned ${selectedSlug} to ${assignTrainer.username}.` })
      setSelectedSlug("")
      load()
      setAssignTrainer((prev) =>
        prev
          ? {
              ...prev,
              assignedCourseSlugs: Array.from(new Set([...(prev.assignedCourseSlugs || []), selectedSlug])),
            }
          : null
      )
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to assign course") })
    } finally {
      setSaving(false)
    }
  }

  const handleRemoveCourse = async (slug) => {
    if (!assignTrainer) return
    setSaving(true)
    try {
      await removeTrainerFromCourse(slug, assignTrainer.id)
      setBanner({ tone: "success", message: `Unassigned ${slug} from ${assignTrainer.username}.` })
      load()
      setAssignTrainer((prev) =>
        prev
          ? {
              ...prev,
              assignedCourseSlugs: (prev.assignedCourseSlugs || []).filter((s) => s !== slug),
            }
          : null
      )
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to unassign course") })
    } finally {
      setSaving(false)
    }
  }

  const handleCreateInvite = async (e) => {
    e.preventDefault()
    setSaving(true)
    setCreatedToken("")
    try {
      const res = await createTrainerInvitation(inviteForm)
      setCreatedToken(res.data?.inviteToken || "")
      setBanner({ tone: "success", message: `Invitation created for ${inviteForm.email}.` })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to create invitation") })
    } finally {
      setSaving(false)
    }
  }

  const handleRevokeInvite = async (id) => {
    try {
      await revokeTrainerInvitation(id)
      setBanner({ tone: "success", message: "Invitation revoked." })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to revoke invitation") })
    }
  }

  const confirmStatus = async () => {
    const { trainer, nextStatus } = confirmState
    if (!trainer) return
    setSaving(true)
    try {
      await updateAdminTrainerStatus(trainer.id, nextStatus)
      setBanner({ tone: "success", message: `${trainer.username} marked ${nextStatus}.` })
      setConfirmState({ open: false, trainer: null, nextStatus: "" })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to update trainer status") })
    } finally {
      setSaving(false)
    }
  }

  return (
    <ManagementShell
      mode="admin"
      title="Trainers"
      subtitle="Manage trainer accounts, granular permissions, course assignments, and invitations."
      actions={
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => {
              setCreatedToken("")
              setInviteForm({ email: "", fullName: "", note: "", expiresInDays: 7 })
              setInviteModal(true)
            }}
            className="rounded-xl border border-[var(--cv-border)] bg-[var(--cv-surface)] px-3.5 py-2 text-sm font-medium text-[var(--cv-text)] hover:bg-[var(--cv-surface-2)]"
          >
            Invite Trainer
          </button>
          <button
            type="button"
            onClick={openCreate}
            className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
          >
            + Add Trainer
          </button>
        </div>
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <div className="mb-4 flex gap-2 border-b border-[var(--cv-border)]">
        {[
          { id: "trainers", label: `Trainers (${trainers.length})` },
          { id: "invitations", label: `Invitations (${invitations.length})` },
        ].map((item) => (
          <button
            key={item.id}
            type="button"
            onClick={() => setTab(item.id)}
            className={`px-4 py-2 text-sm font-semibold border-b-2 transition-colors ${
              tab === item.id
                ? "border-emerald-600 text-emerald-700 dark:text-emerald-400"
                : "border-transparent text-[var(--cv-muted)] hover:text-[var(--cv-text)]"
            }`}
          >
            {item.label}
          </button>
        ))}
      </div>

      {tab === "trainers" ? (
        <Panel>
          <div className="mb-4 flex flex-wrap gap-3">
            <input
              type="search"
              value={q}
              onChange={(e) => setQ(e.target.value)}
              placeholder="Search trainers..."
              className="cv-input !py-2 flex-1 min-w-[220px]"
            />
            <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)} className="cv-input !py-2 w-44">
              <option value="ALL">All Statuses</option>
              <option value="ACTIVE">Active</option>
              <option value="SUSPENDED">Suspended</option>
              <option value="DEACTIVATED">Deactivated</option>
            </select>
          </div>
          {loading ? (
            <TableSkeleton rows={5} />
          ) : trainers.length === 0 ? (
            <EmptyState title="No trainers found" description="Create a trainer account or send an invitation." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                    <th className="py-2.5 pr-3">Trainer</th>
                    <th className="py-2.5 pr-3">Email</th>
                    <th className="py-2.5 pr-3">Courses</th>
                    <th className="py-2.5 pr-3">Jobs Access</th>
                    <th className="py-2.5 pr-3">Status</th>
                    <th className="py-2.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--cv-border)]">
                  {trainers.map((t) => (
                    <tr key={t.id}>
                      <td className="py-2.5 pr-3">
                        <p className="font-semibold text-[var(--cv-text)]">{t.fullName || t.username}</p>
                        <p className="text-xs text-[var(--cv-muted)]">@{t.username}</p>
                      </td>
                      <td className="py-2.5 pr-3 text-[var(--cv-muted)]">{t.email}</td>
                      <td className="py-2.5 pr-3 tabular-nums text-[var(--cv-text)]">{t.courseCount ?? 0}</td>
                      <td className="py-2.5 pr-3">
                        <StatusBadge value={t.permissions?.canManageJobs ? "ACTIVE" : "DRAFT"} />
                      </td>
                      <td className="py-2.5 pr-3">
                        <StatusBadge value={t.accountStatus} />
                      </td>
                      <td className="py-2.5 text-right whitespace-nowrap space-x-2">
                        <button type="button" onClick={() => openEdit(t)} className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                          Edit
                        </button>
                        <button type="button" onClick={() => openPermissions(t)} className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                          Permissions
                        </button>
                        <button type="button" onClick={() => setAssignTrainer(t)} className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                          Courses
                        </button>
                        {t.accountStatus === "ACTIVE" ? (
                          <button
                            type="button"
                            onClick={() => setConfirmState({ open: true, trainer: t, nextStatus: "SUSPENDED" })}
                            className="text-xs font-medium text-red-600 dark:text-red-400 hover:underline"
                          >
                            Suspend
                          </button>
                        ) : (
                          <button
                            type="button"
                            onClick={() => setConfirmState({ open: true, trainer: t, nextStatus: "ACTIVE" })}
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
        </Panel>
      ) : (
        <Panel title="Trainer Invitations" description="Invitation tokens are hashed with SHA-256 on the server and shown only once upon creation.">
          {invitations.length === 0 ? (
            <EmptyState title="No invitations yet" description="Use Invite Trainer to issue a one-time onboarding token." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                    <th className="py-2 pr-3">Email</th>
                    <th className="py-2 pr-3">Name</th>
                    <th className="py-2 pr-3">Status</th>
                    <th className="py-2 pr-3">Expires</th>
                    <th className="py-2 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--cv-border)]">
                  {invitations.map((inv) => (
                    <tr key={inv.id}>
                      <td className="py-2 pr-3 font-medium text-[var(--cv-text)]">{inv.email}</td>
                      <td className="py-2 pr-3 text-[var(--cv-muted)]">{inv.fullName || "—"}</td>
                      <td className="py-2 pr-3"><StatusBadge value={inv.status} /></td>
                      <td className="py-2 pr-3 text-[var(--cv-muted)]">{formatShortDate(inv.expiresAt)}</td>
                      <td className="py-2 text-right">
                        {inv.status === "PENDING" && (
                          <button
                            type="button"
                            onClick={() => handleRevokeInvite(inv.id)}
                            className="text-xs font-medium text-red-600 dark:text-red-400 hover:underline"
                          >
                            Revoke
                          </button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Panel>
      )}

      {/* Create/Edit Trainer */}
      <Modal open={trainerModal} title={editing ? `Edit ${editing.username}` : "Add Trainer"} onClose={() => setTrainerModal(false)}>
        <form onSubmit={saveTrainer} className="space-y-3 text-sm">
          {!editing && (
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Username</label>
              <input required value={form.username} onChange={(e) => setForm({ ...form, username: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
          )}
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Email</label>
            <input required type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Full Name</label>
            <input value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Headline / Expertise</label>
            <input value={form.headline} onChange={(e) => setForm({ ...form, headline: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          {!editing && (
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Temporary Password (min 8 chars)</label>
              <input required minLength={8} type="password" value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
          )}
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setTrainerModal(false)} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">
              {saving ? "Saving..." : editing ? "Save Changes" : "Create Trainer"}
            </button>
          </div>
        </form>
      </Modal>

      {/* Permissions Modal */}
      <Modal open={Boolean(permTrainer)} title={`Permissions · ${permTrainer?.username || ""}`} onClose={() => setPermTrainer(null)}>
        <div className="space-y-3 text-sm">
          {PERM_LABELS.map((item) => (
            <label key={item.key} className="flex items-center justify-between gap-3 rounded-xl border border-[var(--cv-border)] px-3 py-2.5 cursor-pointer">
              <span className="text-[var(--cv-text)]">{item.label}</span>
              <input
                type="checkbox"
                checked={Boolean(perms[item.key])}
                onChange={(e) => setPerms({ ...perms, [item.key]: e.target.checked })}
                className="h-4 w-4 accent-emerald-600"
              />
            </label>
          ))}
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setPermTrainer(null)} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="button" disabled={saving} onClick={savePermissions} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">
              {saving ? "Saving..." : "Save Permissions"}
            </button>
          </div>
        </div>
      </Modal>

      {/* Course Assignments Modal */}
      <Modal open={Boolean(assignTrainer)} title={`Courses · ${assignTrainer?.username || ""}`} onClose={() => setAssignTrainer(null)}>
        <div className="space-y-4 text-sm">
          <div className="flex gap-2">
            <select value={selectedSlug} onChange={(e) => setSelectedSlug(e.target.value)} className="cv-input !py-2 flex-1">
              <option value="">Select a course to assign...</option>
              {courses.map((c) => (
                <option key={c.slug} value={c.slug}>
                  {c.title} ({c.slug})
                </option>
              ))}
            </select>
            <button
              type="button"
              disabled={!selectedSlug || saving}
              onClick={handleAssignCourse}
              className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50"
            >
              Assign
            </button>
          </div>
          <div className="space-y-2">
            <p className="text-xs font-semibold uppercase text-[var(--cv-muted)]">Assigned / Owned Courses</p>
            {(assignTrainer?.assignedCourseSlugs || []).length === 0 ? (
              <p className="text-xs text-[var(--cv-muted)]">No courses assigned yet.</p>
            ) : (
              assignTrainer.assignedCourseSlugs.map((slug) => (
                <div key={slug} className="flex items-center justify-between rounded-xl border border-[var(--cv-border)] px-3 py-2">
                  <span className="font-mono text-xs text-[var(--cv-text)]">{slug}</span>
                  <button
                    type="button"
                    onClick={() => handleRemoveCourse(slug)}
                    className="text-xs text-red-600 dark:text-red-400 hover:underline"
                  >
                    Remove assignment
                  </button>
                </div>
              ))
            )}
          </div>
        </div>
      </Modal>

      {/* Invite Modal */}
      <Modal open={inviteModal} title="Invite Trainer" onClose={() => setInviteModal(false)}>
        <form onSubmit={handleCreateInvite} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Email</label>
            <input required type="email" value={inviteForm.email} onChange={(e) => setInviteForm({ ...inviteForm, email: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Full Name</label>
            <input value={inviteForm.fullName} onChange={(e) => setInviteForm({ ...inviteForm, fullName: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Expires in (days)</label>
            <input type="number" min={1} max={30} value={inviteForm.expiresInDays} onChange={(e) => setInviteForm({ ...inviteForm, expiresInDays: Number(e.target.value) })} className="cv-input !py-2 w-28" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Note</label>
            <textarea rows={2} value={inviteForm.note} onChange={(e) => setInviteForm({ ...inviteForm, note: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          {createdToken && (() => {
            const origin = typeof window !== "undefined" ? window.location.origin : ""
            const inviteLink = `${origin}/trainer/accept-invite?token=${encodeURIComponent(createdToken)}`
            return (
              <div className="rounded-xl border border-emerald-500/40 bg-emerald-500/10 p-3 text-xs space-y-2">
                <div>
                  <p className="font-semibold text-emerald-800 dark:text-emerald-300 mb-1">
                    One-time invitation token (copy now — not shown again):
                  </p>
                  <code className="block break-all font-mono text-[var(--cv-text)]">{createdToken}</code>
                </div>
                <div>
                  <p className="font-semibold text-emerald-800 dark:text-emerald-300 mb-1">Activation link:</p>
                  <div className="flex items-start gap-2">
                    <code className="block flex-1 break-all font-mono text-[var(--cv-text)]">{inviteLink}</code>
                    <button
                      type="button"
                      onClick={() => {
                        if (typeof navigator !== "undefined" && navigator.clipboard?.writeText) {
                          navigator.clipboard.writeText(inviteLink).catch(() => {})
                        }
                      }}
                      className="shrink-0 rounded-lg border border-emerald-600/40 px-2.5 py-1 text-[11px] font-semibold text-emerald-800 dark:text-emerald-300 hover:bg-emerald-500/20"
                    >
                      Copy Link
                    </button>
                  </div>
                </div>
              </div>
            )
          })()}
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setInviteModal(false)} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Close</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">
              {saving ? "Creating..." : "Generate Invite"}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={confirmState.open}
        title={`${confirmState.nextStatus === "SUSPENDED" ? "Suspend" : "Activate"} trainer`}
        message={
          confirmState.nextStatus === "SUSPENDED"
            ? `Suspend ${confirmState.trainer?.username}? Their active sessions will be revoked immediately.`
            : `Restore access for ${confirmState.trainer?.username}?`
        }
        confirmLabel={confirmState.nextStatus === "SUSPENDED" ? "Suspend" : "Activate"}
        danger={confirmState.nextStatus === "SUSPENDED"}
        busy={saving}
        onCancel={() => setConfirmState({ open: false, trainer: null, nextStatus: "" })}
        onConfirm={confirmStatus}
      />
    </ManagementShell>
  )
}
