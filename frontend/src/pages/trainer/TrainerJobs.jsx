import { useCallback, useEffect, useState } from "react"
import ManagementShell from "../../components/management/ManagementShell"
import { Banner, EmptyState, Modal, Panel, StatusBadge, TableSkeleton, getApiErrorMessage } from "../../components/management/ui"
import {
  createTrainerJob,
  getTrainerJob,
  listTrainerJobs,
  updateTrainerJob,
  updateTrainerJobStatus,
} from "../../api/trainerCourseApi"

const EMPTY_JOB = {
  title: "",
  companyName: "",
  location: "",
  employmentType: "FULL_TIME",
  workArrangement: "REMOTE",
  description: "",
  requiredSkills: "",
  experienceRequirement: "",
  currency: "INR",
}

export default function TrainerJobs() {
  const [jobs, setJobs] = useState([])
  const [loading, setLoading] = useState(true)
  const [forbidden, setForbidden] = useState(false)
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })
  const [modal, setModal] = useState({ open: false, job: null })
  const [form, setForm] = useState(EMPTY_JOB)

  const load = useCallback(() => {
    setLoading(true)
    setForbidden(false)
    listTrainerJobs({ page: 0, size: 50 })
      .then((res) => setJobs(Array.isArray(res.data?.content) ? res.data.content : []))
      .catch((err) => {
        if (err?.response?.status === 403) {
          setForbidden(true)
        } else {
          setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to load jobs") })
        }
      })
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const openCreate = () => {
    setForm(EMPTY_JOB)
    setModal({ open: true, job: null })
  }

  const openEdit = async (j) => {
    try {
      const res = await getTrainerJob(j.id)
      const detail = res.data || j
      setForm({
        title: detail.title || "",
        companyName: detail.companyName || "",
        location: detail.location || "",
        employmentType: detail.employmentType || "FULL_TIME",
        workArrangement: detail.workArrangement || "REMOTE",
        description: detail.description || "",
        requiredSkills: Array.isArray(detail.requiredSkills) ? detail.requiredSkills.join(", ") : detail.requiredSkills || "",
        experienceRequirement: detail.experienceRequirement || "",
        currency: detail.currency || "INR",
      })
      setModal({ open: true, job: detail })
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to load job details") })
    }
  }

  const handleSave = async (e) => {
    e.preventDefault()
    setSaving(true)
    try {
      if (modal.job) await updateTrainerJob(modal.job.id, form)
      else await createTrainerJob(form)
      setBanner({ tone: "success", message: `Job ${modal.job ? "updated" : "created"}.` })
      setModal({ open: false, job: null })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err, "Unable to save job") })
    } finally {
      setSaving(false)
    }
  }

  const toggleStatus = async (job) => {
    const next = job.status === "PUBLISHED" ? "DRAFT" : "PUBLISHED"
    try {
      await updateTrainerJobStatus(job.id, next)
      setBanner({ tone: "success", message: `${job.title} moved to ${next}.` })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err) })
    }
  }

  return (
    <ManagementShell
      mode="trainer"
      title="Job Board"
      subtitle="Permission-gated job posting management for authorized trainers."
      actions={
        !forbidden && (
          <button type="button" onClick={openCreate} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700">
            + Post Job
          </button>
        )
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <Panel>
        {loading ? (
          <TableSkeleton rows={5} />
        ) : forbidden ? (
          <EmptyState
            title="Job management access not enabled"
            description="Ask an administrator to enable the Job Management permission on your trainer account."
          />
        ) : jobs.length === 0 ? (
          <EmptyState title="No job postings yet" description="Create your first draft job posting." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                  <th className="py-2.5 pr-3">Role</th>
                  <th className="py-2.5 pr-3">Company</th>
                  <th className="py-2.5 pr-3">Type</th>
                  <th className="py-2.5 pr-3">Status</th>
                  <th className="py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--cv-border)]">
                {jobs.map((j) => (
                  <tr key={j.id}>
                    <td className="py-2.5 pr-3 font-semibold text-[var(--cv-text)]">{j.title}</td>
                    <td className="py-2.5 pr-3 text-[var(--cv-muted)]">{j.companyName}</td>
                    <td className="py-2.5 pr-3 text-xs text-[var(--cv-muted)]">{j.employmentType} · {j.workArrangement}</td>
                    <td className="py-2.5 pr-3"><StatusBadge value={j.status} /></td>
                    <td className="py-2.5 text-right space-x-3 whitespace-nowrap">
                      <button type="button" onClick={() => openEdit(j)} className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">Edit</button>
                      <button type="button" onClick={() => toggleStatus(j)} className="text-xs font-medium text-[var(--cv-muted)] hover:text-[var(--cv-text)]">
                        {j.status === "PUBLISHED" ? "Unpublish" : "Publish"}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Panel>

      <Modal open={modal.open} title={modal.job ? "Edit Job Posting" : "New Job Posting"} onClose={() => setModal({ open: false, job: null })}>
        <form onSubmit={handleSave} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Title</label>
            <input required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Company</label>
              <input required value={form.companyName} onChange={(e) => setForm({ ...form, companyName: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Location</label>
              <input value={form.location} onChange={(e) => setForm({ ...form, location: e.target.value })} className="cv-input !py-2 w-full" />
            </div>
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Employment Type</label>
              <select value={form.employmentType} onChange={(e) => setForm({ ...form, employmentType: e.target.value })} className="cv-input !py-2 w-full">
                <option value="FULL_TIME">Full Time</option>
                <option value="INTERNSHIP">Internship</option>
                <option value="PART_TIME">Part Time</option>
                <option value="CONTRACT">Contract</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Work Arrangement</label>
              <select value={form.workArrangement} onChange={(e) => setForm({ ...form, workArrangement: e.target.value })} className="cv-input !py-2 w-full">
                <option value="REMOTE">Remote</option>
                <option value="HYBRID">Hybrid</option>
                <option value="ON_SITE">On-site</option>
              </select>
            </div>
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Description</label>
            <textarea required rows={3} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Required Skills (comma-separated)</label>
            <input value={form.requiredSkills} onChange={(e) => setForm({ ...form, requiredSkills: e.target.value })} className="cv-input !py-2 w-full" />
          </div>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setModal({ open: false, job: null })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">Cancel</button>
            <button type="submit" disabled={saving} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white">
              {saving ? "Saving..." : "Save Job"}
            </button>
          </div>
        </form>
      </Modal>
    </ManagementShell>
  )
}
