import { useCallback, useEffect, useState } from "react"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, EmptyState, Panel, TableSkeleton, formatShortDate, getApiErrorMessage } from "../../components/management/ui"
import { listPlatformSettings, savePlatformSetting } from "../../api/adminApi"

export default function AdminSettings() {
  const [settings, setSettings] = useState([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })
  const [form, setForm] = useState({ settingKey: "", settingValue: "", category: "GENERAL", description: "" })

  const load = useCallback(() => {
    setLoading(true)
    listPlatformSettings()
      .then((res) => setSettings(Array.isArray(res.data) ? res.data : []))
      .catch((err) => setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to load settings") }))
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const handleSave = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      await savePlatformSetting(form)
      setBanner({ tone: "success", message: `Saved setting "${form.settingKey}".` })
      setForm({ settingKey: "", settingValue: "", category: "GENERAL", description: "" })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save setting") })
    } finally {
      setSaving(false)
    }
  }

  return (
    <ManagementShell
      mode="admin"
      title="Platform Settings"
      subtitle="Manage non-sensitive platform configuration flags. Keep secrets in server environment variables."
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <Panel title="Configured Settings" className="lg:col-span-2">
          {loading ? (
            <TableSkeleton rows={5} />
          ) : settings.length === 0 ? (
            <EmptyState title="No custom settings yet" description="Add a key-value setting on the right." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead>
                  <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                    <th className="py-2 pr-3">Key</th>
                    <th className="py-2 pr-3">Value</th>
                    <th className="py-2 pr-3">Category</th>
                    <th className="py-2 pr-3">Updated</th>
                    <th className="py-2 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[var(--cv-border)]">
                  {settings.map((s) => (
                    <tr key={s.settingKey}>
                      <td className="py-2 pr-3 font-mono text-xs font-semibold text-[var(--cv-text)]">{s.settingKey}</td>
                      <td className="py-2 pr-3 text-[var(--cv-muted)] max-w-[200px] truncate">{s.settingValue || "—"}</td>
                      <td className="py-2 pr-3 text-xs text-[var(--cv-muted)]">{s.category}</td>
                      <td className="py-2 pr-3 text-xs text-[var(--cv-muted)]">{formatShortDate(s.updatedAt)}</td>
                      <td className="py-2 text-right">
                        <button
                          type="button"
                          onClick={() =>
                            setForm({
                              settingKey: s.settingKey,
                              settingValue: s.settingValue || "",
                              category: s.category || "GENERAL",
                              description: s.description || "",
                            })
                          }
                          className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline"
                        >
                          Edit
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Panel>

        <Panel title="Add / Update Setting">
          <form onSubmit={handleSave} className="space-y-3 text-sm">
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Key</label>
              <input required placeholder="platform.support_email" value={form.settingKey} onChange={(e) => setForm({ ...form, settingKey: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Value</label>
              <input value={form.settingValue} onChange={(e) => setForm({ ...form, settingValue: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Category</label>
              <select value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })} className="cv-input !py-2 w-full">
                <option value="GENERAL">GENERAL</option>
                <option value="COURSES">COURSES</option>
                <option value="JOBS">JOBS</option>
                <option value="NOTIFICATIONS">NOTIFICATIONS</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Description</label>
              <textarea rows={2} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
            <button type="submit" disabled={saving} className="w-full rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50">
              {saving ? "Saving..." : "Save Setting"}
            </button>
          </form>
        </Panel>
      </div>
    </ManagementShell>
  )
}
