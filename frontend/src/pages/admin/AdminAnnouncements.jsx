import { useCallback, useEffect, useState } from "react"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, ConfirmModal, EmptyState, Modal, Panel, StatusBadge, TableSkeleton, formatShortDate, getApiErrorMessage } from "../../components/management/ui"
import {
  broadcastNotification,
  createAdminAnnouncement,
  deleteAdminAnnouncement,
  listAdminAnnouncements,
  updateAdminAnnouncement,
} from "../../api/adminApi"

export default function AdminAnnouncements() {
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })
  const [modal, setModal] = useState({ open: false, item: null })
  const [form, setForm] = useState({ title: "", body: "", audience: "ALL", courseSlug: "" })
  const [broadcast, setBroadcast] = useState({ title: "", body: "", audience: "ALL", category: "ANNOUNCEMENT", link: "" })
  const [deleteItem, setDeleteItem] = useState(null)

  const load = useCallback(() => {
    setLoading(true)
    listAdminAnnouncements()
      .then((res) => setItems(Array.isArray(res.data) ? res.data : []))
      .catch((err) => setBanner({ tone: "error", message: getApiErrorMessage(err, "Failed to load announcements") }))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    setForm({ title: "", body: "", audience: "ALL", courseSlug: "" })
    setModal({ open: true, item: null })
  }

  const openEdit = (a) => {
    setForm({ title: a.title || "", body: a.body || "", audience: a.audience || "ALL", courseSlug: a.courseSlug || "" })
    setModal({ open: true, item: a })
  }

  const saveAnnouncement = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      if (modal.item) await updateAdminAnnouncement(modal.item.id, form)
      else await createAdminAnnouncement(form)
      setBanner({ tone: "success", message: `Announcement ${modal.item ? "updated" : "published"}.` })
      setModal({ open: false, item: null })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err) })
    } finally {
      setSaving(false)
    }
  }

  const sendBroadcast = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      const res = await broadcastNotification(broadcast)
      setBanner({
        tone: "success",
        message: `Broadcast delivered to ${res.data?.recipientsNotified ?? 0} active user(s).`,
      })
      setBroadcast({ title: "", body: "", audience: "ALL", category: "ANNOUNCEMENT", link: "" })
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Broadcast failed") })
    } finally {
      setSaving(false)
    }
  }

  return (
    <ManagementShell
      mode="admin"
      title="Announcements & Broadcasts"
      subtitle="Publish persistent announcements or send instant in-app notifications."
      actions={
        <button type="button" onClick={openCreate} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700">
          + New Announcement
        </button>
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Panel title="Published Announcements" className="lg:col-span-2">
          {loading ? (
            <TableSkeleton rows={5} />
          ) : items.length === 0 ? (
            <EmptyState title="No announcements yet" />
          ) : (
            <div className="space-y-3">
              {items.map((a) => (
                <article key={a.id} className="rounded-xl border border-[var(--cv-border)] p-4">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <h3 className="font-semibold text-[var(--cv-text)]">{a.title}</h3>
                      <p className="text-xs text-[var(--cv-muted)] mt-0.5">
                        By {a.author} · {formatShortDate(a.createdAt)}
                        {a.courseSlug ? ` · Course: ${a.courseSlug}` : ""}
                      </p>
                    </div>
                    <StatusBadge value={a.audience} />
                  </div>
                  <p className="mt-2 text-sm text-[var(--cv-muted)] whitespace-pre-line">{a.body}</p>
                  <div className="mt-3 flex gap-3 text-xs">
                    <button type="button" onClick={() => openEdit(a)} className="font-medium text-emerald-700 dark:text-emerald-400 hover:underline">Edit</button>
                    <button type="button" onClick={() => setDeleteItem(a)} className="font-medium text-red-600 dark:text-red-400 hover:underline">Delete</button>
                  </div>
                </article>
              ))}
            </div>
          )}
        </Panel>

        <Panel title="Send Notification Broadcast" description="Creates an unread in-app notification for every active user in the selected audience.">
          <form onSubmit={sendBroadcast} className="space-y-3 text-sm">
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Audience</label>
              <select value={broadcast.audience} onChange={(e) => setBroadcast({ ...broadcast, audience: e.target.value })} className="cv-input !py-2 w-full">
                <option value="ALL">All Users</option>
                <option value="STUDENT">Students Only</option>
                <option value="TRAINER">Trainers Only</option>
                <option value="ADMIN">Admins Only</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Title</label>
              <input required value={broadcast.title} onChange={(e) => setBroadcast({ ...broadcast, title: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Message</label>
              <textarea required rows={3} value={broadcast.body} onChange={(e) => setBroadcast({ ...broadcast, body: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Target Link (optional)</label>
              <input value={broadcast.link} onChange={(e) => setBroadcast({ ...broadcast, link: e.target.value })} placeholder="/courses" className="cv-input !py-2 w-full" />
            </div>
            <button type="submit" disabled={saving} className="w-full rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">
              {saving ? "Sending..." : "Send Broadcast"}
            </button>
          </form>
        </Panel>
      </div>

      <Modal open={modal.open} title={modal.item ? "Edit Announcement" : "New Announcement"} onClose={() => setModal({ open: false, item: null })}>
        <form onSubmit={saveAnnouncement} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Title</label>
            <input required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Audience</label>
              <select value={form.audience} onChange={(e) => setForm({ ...form, audience: e.target.value })} className="cv-input !py-2 w-full">
                <option value="ALL">ALL</option>
                <option value="STUDENT">STUDENT</option>
                <option value="TRAINER">TRAINER</option>
                <option value="ADMIN">ADMIN</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Course Slug (optional)</label>
              <input value={form.courseSlug} onChange={(e) => setForm({ ...form, courseSlug: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Body</label>
            <textarea required rows={4} value={form.body} onChange={(e) => setForm({ ...form, body: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setModal({ open: false, item: null })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white">Save</button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={Boolean(deleteItem)}
        title="Delete announcement"
        message={`Delete "${deleteItem?.title}"?`}
        confirmLabel="Delete"
        danger
        busy={saving}
        onCancel={() => setDeleteItem(null)}
        onConfirm={async () => {
          setSaving(true)
          try {
            await deleteAdminAnnouncement(deleteItem.id)
            setBanner({ tone: "success", message: "Announcement deleted." })
            setDeleteItem(null)
            load()
          } catch (err) {
            setBanner({ tone: "error", message: getApiErrorMessage(err) })
          } finally {
            setSaving(false)
          }
        }}
      />
    </ManagementShell>
  )
}
