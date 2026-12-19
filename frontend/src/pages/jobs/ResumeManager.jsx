import { useCallback, useEffect, useRef, useState } from "react"
import { deleteResume, downloadResume, listResumes, uploadResume } from "../../api/resumeApi"

const ACCEPTED = ".pdf,.doc,.docx"
const MAX_BYTES = 5 * 1024 * 1024

function ResumeManager() {
  const [resumes, setResumes] = useState([])
  const [file, setFile] = useState(null)
  const [label, setLabel] = useState("")
  const [error, setError] = useState("")
  const [message, setMessage] = useState("")
  const [uploading, setUploading] = useState(false)
  const fileInput = useRef(null)

  const load = useCallback(() => {
    listResumes()
      .then((response) => setResumes(response.data))
      .catch((err) => setError(err.response?.data?.message || "Could not load resumes"))
  }, [])

  useEffect(() => {
    load()
  }, [load])

  const handleUpload = async (event) => {
    event.preventDefault()
    setError("")
    setMessage("")
    if (!file) {
      setError("Choose a resume file first")
      return
    }
    if (file.size > MAX_BYTES) {
      setError("Resume must be 5 MB or smaller")
      return
    }
    setUploading(true)
    try {
      await uploadResume(file, label)
      setFile(null)
      setLabel("")
      if (fileInput.current) fileInput.current.value = ""
      setMessage("Resume uploaded")
      load()
    } catch (err) {
      setError(err.response?.data?.message || "Could not upload resume")
    } finally {
      setUploading(false)
    }
  }

  const handleDelete = async (resume) => {
    if (!window.confirm(`Delete "${resume.label || resume.originalFileName}"?`)) return
    try {
      await deleteResume(resume.id)
      setResumes((previous) => previous.filter((item) => item.id !== resume.id))
    } catch (err) {
      setError(err.response?.data?.message || "Could not delete resume")
    }
  }

  const handleDownload = async (resume, preview = false) => {
    try {
      const response = await downloadResume(resume.id)
      const url = URL.createObjectURL(response.data)
      if (preview) {
        window.open(url, "_blank", "noopener,noreferrer")
      } else {
        const anchor = document.createElement("a")
        anchor.href = url
        anchor.download = resume.originalFileName || "resume"
        document.body.appendChild(anchor)
        anchor.click()
        anchor.remove()
      }
      setTimeout(() => URL.revokeObjectURL(url), 10000)
    } catch (err) {
      setError(err.response?.data?.message || "Could not download resume")
    }
  }

  return (
    <div className="mx-auto max-w-4xl px-4 py-8">
      <h1 className="text-2xl font-black tracking-tight">My resumes</h1>
      <p className="mt-1 text-sm text-[var(--cv-muted)]">Upload PDF, DOC or DOCX resumes (max 5 MB). Files are private to you and authorized reviewers.</p>

      {error && <p role="alert" className="mt-4 rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm text-red-400">{error}</p>}
      {message && <p className="mt-4 rounded-xl border border-emerald-500/20 bg-emerald-500/10 p-3 text-sm text-emerald-700 dark:text-emerald-400">{message}</p>}

      <form onSubmit={handleUpload} className="mt-6 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-5">
        <h2 className="text-sm font-bold">Upload a resume</h2>
        <div className="mt-3 grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            File
            <input ref={fileInput} type="file" accept={ACCEPTED} onChange={(event) => setFile(event.target.files?.[0] || null)} className="cv-input" />
          </label>
          <label className="flex flex-col gap-1 text-xs font-medium text-[var(--cv-muted)]">
            Label (optional)
            <input className="cv-input" value={label} onChange={(event) => setLabel(event.target.value)} placeholder="e.g. Backend resume" maxLength={120} />
          </label>
          <button type="submit" disabled={uploading} className="cv-primary-btn text-sm disabled:opacity-60">
            {uploading ? "Uploading…" : "Upload"}
          </button>
        </div>
      </form>

      <ul className="mt-6 space-y-3">
        {resumes.map((resume) => (
          <li key={resume.id} className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-[var(--cv-border)] bg-[var(--cv-surface)] p-4">
            <div className="min-w-0">
              <p className="truncate font-bold">{resume.label || resume.originalFileName}</p>
              <p className="text-xs text-[var(--cv-muted)]">
                {resume.originalFileName} · {(resume.sizeBytes / 1024).toFixed(0)} KB · {new Date(resume.createdAt).toLocaleDateString()}
              </p>
            </div>
            <div className="flex gap-2">
              <button type="button" onClick={() => handleDownload(resume, true)} className="cv-secondary-btn text-xs">Preview</button>
              <button type="button" onClick={() => handleDownload(resume)} className="cv-secondary-btn text-xs">Download</button>
              <button type="button" onClick={() => handleDelete(resume)} className="cv-secondary-btn text-xs text-red-400">Delete</button>
            </div>
          </li>
        ))}
        {resumes.length === 0 && (
          <li className="rounded-2xl border border-dashed border-[var(--cv-border)] p-8 text-center text-sm text-[var(--cv-muted)]">
            No resumes uploaded yet.
          </li>
        )}
      </ul>
    </div>
  )
}

export default ResumeManager
