import { useCallback, useEffect, useState } from "react"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, ConfirmModal, EmptyState, Modal, Panel, StatusBadge, TableSkeleton, getApiErrorMessage } from "../../components/management/ui"
import {
  createCourseCategory,
  createJobCategory,
  deleteCourseCategory,
  deleteJobCategory,
  listCourseCategories,
  listJobCategories,
  updateCourseCategory,
  updateJobCategory,
} from "../../api/adminApi"

export default function AdminCategories() {
  const [tab, setTab] = useState("course")
  const [courseCats, setCourseCats] = useState([])
  const [jobCats, setJobCats] = useState([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })
  const [modal, setModal] = useState({ open: false, item: null })
  const [form, setForm] = useState({ name: "", slug: "", description: "", displayOrder: 0, active: true })
  const [deleteItem, setDeleteItem] = useState(null)

  const load = useCallback(() => {
    setLoading(true)
    Promise.all([listCourseCategories(), listJobCategories()])
      .then(([cRes, jRes]) => {
        setCourseCats(Array.isArray(cRes.data) ? cRes.data : [])
        setJobCats(Array.isArray(jRes.data) ? jRes.data : [])
      })
      .catch((err) => setBanner({ tone: "error", message: getApiErrorMessage(err, "Failed to load categories") }))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    setForm({ name: "", slug: "", description: "", displayOrder: 0, active: true })
    setModal({ open: true, item: null })
  }

  const openEdit = (item) => {
    setForm({
      name: item.name || "",
      slug: item.slug || "",
      description: item.description || "",
      displayOrder: item.displayOrder ?? 0,
      active: item.active !== false,
    })
    setModal({ open: true, item })
  }

  const handleSave = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      if (tab === "course") {
        if (modal.item) await updateCourseCategory(modal.item.id, form)
        else await createCourseCategory(form)
      } else {
        if (modal.item) await updateJobCategory(modal.item.id, form)
        else await createJobCategory(form)
      }
      setBanner({ tone: "success", message: `Category ${modal.item ? "updated" : "created"}.` })
      setModal({ open: false, item: null })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save category") })
    } finally {
      setSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deleteItem) return
    setSaving(true)
    try {
      if (tab === "course") await deleteCourseCategory(deleteItem.id)
      else await deleteJobCategory(deleteItem.id)
      setBanner({ tone: "success", message: `Deleted ${deleteItem.name}.` })
      setDeleteItem(null)
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to delete category") })
    } finally {
      setSaving(false)
    }
  }

  const items = tab === "course" ? courseCats : jobCats

  return (
    <ManagementShell
      mode="admin"
      title="Categories"
      subtitle="Organize course tracks and job portal taxonomies."
      actions={
        <button type="button" onClick={openCreate} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700">
          + New {tab === "course" ? "Course" : "Job"} Category
        </button>
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <div className="mb-4 flex gap-2 border-b border-[var(--cv-border)]">
        <button
          type="button"
          onClick={() => setTab("course")}
          className={`px-4 py-2 text-sm font-semibold border-b-2 ${
            tab === "course" ? "border-emerald-600 text-emerald-700 dark:text-emerald-400" : "border-transparent text-[var(--cv-muted)]"
          }`}
        >
          Course Categories ({courseCats.length})
        </button>
        <button
          type="button"
          onClick={() => setTab("job")}
          className={`px-4 py-2 text-sm font-semibold border-b-2 ${
            tab === "job" ? "border-emerald-600 text-emerald-700 dark:text-emerald-400" : "border-transparent text-[var(--cv-muted)]"
          }`}
        >
          Job Categories ({jobCats.length})
        </button>
      </div>

      <Panel>
        {loading ? (
          <TableSkeleton rows={4} />
        ) : items.length === 0 ? (
          <EmptyState title="No categories yet" description="Create your first category to keep listings organized." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                  <th className="py-2.5 pr-3">Name</th>
                  <th className="py-2.5 pr-3">Slug</th>
                  {tab === "course" && <th className="py-2.5 pr-3">Order</th>}
                  <th className="py-2.5 pr-3">Status</th>
                  <th className="py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--cv-border)]">
                {items.map((item) => (
                  <tr key={item.id}>
                    <td className="py-2.5 pr-3">
                      <p className="font-semibold text-[var(--cv-text)]">{item.name}</p>
                      {item.description && <p className="text-xs text-[var(--cv-muted)] truncate max-w-md">{item.description}</p>}
                    </td>
                    <td className="py-2.5 pr-3 font-mono text-xs text-[var(--cv-muted)]">{item.slug}</td>
                    {tab === "course" && <td className="py-2.5 pr-3 text-[var(--cv-text)] tabular-nums">{item.displayOrder ?? 0}</td>}
                    <td className="py-2.5 pr-3"><StatusBadge value={item.active ? "ACTIVE" : "ARCHIVED"} /></td>
                    <td className="py-2.5 text-right whitespace-nowrap space-x-3">
                      <button type="button" onClick={() => openEdit(item)} className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                        Edit
                      </button>
                      <button type="button" onClick={() => setDeleteItem(item)} className="text-xs font-medium text-red-600 dark:text-red-400 hover:underline">
                        Delete
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>

      <Modal open={modal.open} title={`${modal.item ? "Edit" : "New"} ${tab === "course" ? "Course" : "Job"} Category`} onClose={() => setModal({ open: false, item: null })}>
        <form onSubmit={handleSave} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Name</label>
            <input required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          {!modal.item && (
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Slug (optional)</label>
              <input value={form.slug} onChange={(e) => setForm({ ...form, slug: e.target.value })} placeholder="auto-generated-from-name" className="cv-input !py-2 w-full" />
            </div>
          )}
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Description</label>
            <textarea rows={2} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          {tab === "course" && (
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Display Order</label>
              <input type="number" value={form.displayOrder} onChange={(e) => setForm({ ...form, displayOrder: Number(e.target.value) })} className="cv-input !py-2 w-28" />
            </div>
          )}
          <label className="flex items-center gap-2 text-[var(--cv-text)]">
            <input type="checkbox" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} className="accent-emerald-600" />
            Active
          </label>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setModal({ open: false, item: null })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white">
              {saving ? "Saving..." : "Save Category"}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={Boolean(deleteItem)}
        title="Delete category"
        message={`Delete "${deleteItem?.name}"?`}
        confirmLabel="Delete"
        danger
        busy={saving}
        onCancel={() => setDeleteItem(null)}
        onConfirm={handleDelete}
      />
    </ManagementShell>
  )
}
