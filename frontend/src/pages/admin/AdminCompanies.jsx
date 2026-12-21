import { useCallback, useEffect, useState } from "react"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, ConfirmModal, EmptyState, Modal, Panel, StatusBadge, TableSkeleton, getApiErrorMessage } from "../../components/management/ui"
import { isSafeHttpUrl } from "../../components/management/VideoEmbedPreview"
import { createCompany, deleteCompany, listCompanies, updateCompany } from "../../api/adminApi"

const EMPTY = { name: "", slug: "", website: "", logoUrl: "", industry: "", location: "", description: "", verified: false, active: true }

export default function AdminCompanies() {
  const [companies, setCompanies] = useState([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })
  const [modal, setModal] = useState({ open: false, item: null })
  const [form, setForm] = useState(EMPTY)
  const [deleteItem, setDeleteItem] = useState(null)

  const load = useCallback(() => {
    setLoading(true)
    listCompanies()
      .then((res) => setCompanies(Array.isArray(res.data) ? res.data : []))
      .catch((err) => setBanner({ tone: "error", message: getApiErrorMessage(err, "Failed to load companies") }))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    setForm(EMPTY)
    setModal({ open: true, item: null })
  }

  const openEdit = (c) => {
    setForm({
      name: c.name || "",
      slug: c.slug || "",
      website: c.website || "",
      logoUrl: c.logoUrl || "",
      industry: c.industry || "",
      location: c.location || "",
      description: c.description || "",
      verified: Boolean(c.verified),
      active: c.active !== false,
    })
    setModal({ open: true, item: c })
  }

  const handleSave = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      if (modal.item) await updateCompany(modal.item.id, form)
      else await createCompany(form)
      setBanner({ tone: "success", message: `Company ${modal.item ? "updated" : "added"}.` })
      setModal({ open: false, item: null })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save company") })
    } finally {
      setSaving(false)
    }
  }

  const handleDelete = async () => {
    if (!deleteItem) return
    setSaving(true)
    try {
      await deleteCompany(deleteItem.id)
      setBanner({ tone: "success", message: `Deleted ${deleteItem.name}.` })
      setDeleteItem(null)
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to delete company") })
    } finally {
      setSaving(false)
    }
  }

  return (
    <ManagementShell
      mode="admin"
      title="Companies"
      subtitle="Manage hiring partners and verified employer profiles."
      actions={
        <button type="button" onClick={openCreate} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700">
          + Add Company
        </button>
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <Panel>
        {loading ? (
          <TableSkeleton rows={5} />
        ) : companies.length === 0 ? (
          <EmptyState title="No companies registered" description="Add hiring partners to manage verified employer records." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                  <th className="py-2.5 pr-3">Company</th>
                  <th className="py-2.5 pr-3">Industry</th>
                  <th className="py-2.5 pr-3">Location</th>
                  <th className="py-2.5 pr-3">Verified</th>
                  <th className="py-2.5 pr-3">Status</th>
                  <th className="py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--cv-border)]">
                {companies.map((c) => (
                  <tr key={c.id}>
                    <td className="py-2.5 pr-3">
                      <p className="font-semibold text-[var(--cv-text)]">{c.name}</p>
                      {c.website && isSafeHttpUrl(c.website) && (
                        <a href={c.website} target="_blank" rel="noopener noreferrer" className="text-xs text-emerald-700 dark:text-emerald-400 hover:underline">
                          {c.website}
                        </a>
                      )}
                    </td>
                    <td className="py-2.5 pr-3 text-[var(--cv-muted)]">{c.industry || "—"}</td>
                    <td className="py-2.5 pr-3 text-[var(--cv-muted)]">{c.location || "—"}</td>
                    <td className="py-2.5 pr-3"><StatusBadge value={c.verified ? "APPROVED" : "PENDING"} /></td>
                    <td className="py-2.5 pr-3"><StatusBadge value={c.active ? "ACTIVE" : "ARCHIVED"} /></td>
                    <td className="py-2.5 text-right whitespace-nowrap space-x-3">
                      <button type="button" onClick={() => openEdit(c)} className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">Edit</button>
                      <button type="button" onClick={() => setDeleteItem(c)} className="text-xs font-medium text-red-600 dark:text-red-400 hover:underline">Delete</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>

      <Modal open={modal.open} title={modal.item ? `Edit ${modal.item.name}` : "Add Company"} onClose={() => setModal({ open: false, item: null })}>
        <form onSubmit={handleSave} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Company Name</label>
            <input required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Industry</label>
              <input value={form.industry} onChange={(e) => setForm({ ...form, industry: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Location</label>
              <input value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Website URL</label>
            <input type="url" value={form.website} onChange={(e) => setForm({ ...form, website: e.target.value })} placeholder="https://" className="cv-input !py-2 w-full" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Logo URL</label>
            <input type="url" value={form.logoUrl} onChange={(e) => setForm({ ...form, logoUrl: e.target.value })} placeholder="https://" className="cv-input !py-2 w-full" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Description</label>
            <textarea rows={2} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div className="flex gap-6">
            <label className="flex items-center gap-2 text-[var(--cv-text)]">
              <input type="checkbox" checked={form.verified} onChange={(e) => setForm({ ...form, verified: e.target.checked })} className="accent-emerald-600" />
              Verified employer
            </label>
            <label className="flex items-center gap-2 text-[var(--cv-text)]">
              <input type="checkbox" checked={form.active} onChange={(e) => setForm({ ...form, active: e.target.checked })} className="accent-emerald-600" />
              Active
            </label>
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setModal({ open: false, item: null })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white">
              {saving ? "Saving..." : "Save Company"}
            </button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        open={Boolean(deleteItem)}
        title="Delete company"
        message={`Delete "${deleteItem?.name}" from the directory?`}
        confirmLabel="Delete"
        danger
        busy={saving}
        onCancel={() => setDeleteItem(null)}
        onConfirm={handleDelete}
      />
    </ManagementShell>
  )
}
