import { useCallback, useEffect, useState } from "react"
import { Link } from "react-router-dom"
import ManagementShell from "../../components/management/ManagementShell"
import {
  Banner,
  ConfirmModal,
  EmptyState,
  Modal,
  Panel,
  StatusBadge,
  TableSkeleton,
  getApiErrorMessage,
} from "../../components/management/ui"
import {
  approveAdminCourse,
  archiveAdminCourse,
  assignTrainerToCourse,
  deleteAdminCourse,
  listAdminCourses,
  listAdminTrainers,
  publishAdminCourse,
  rejectAdminCourse,
  updateAdminCoursePricing,
} from "../../api/adminApi"

export default function AdminCourses() {
  const [courses, setCourses] = useState([])
  const [trainers, setTrainers] = useState([])
  const [filter, setFilter] = useState("ALL")
  const [q, setQ] = useState("")
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [banner, setBanner] = useState({ tone: "info", message: "" })

  const [reviewModal, setReviewModal] = useState({ open: false, course: null, mode: "approve", note: "" })
  const [pricingModal, setPricingModal] = useState({ open: false, course: null, courseType: "FREE", price: 0, currency: "INR", featuredPopular: false })
  const [assignModal, setAssignModal] = useState({ open: false, course: null, trainerId: "" })
  const [deleteTarget, setDeleteTarget] = useState(null)

  const load = useCallback(() => {
    setLoading(true)
    Promise.all([
      listAdminCourses({ status: filter, page: 0, size: 100 }),
      listAdminTrainers({ status: "ACTIVE", page: 0, size: 100 }),
    ])
      .then(([cRes, tRes]) => {
        setCourses(Array.isArray(cRes.data?.items) ? cRes.data.items : [])
        setTrainers(Array.isArray(tRes.data?.items) ? tRes.data.items : [])
      })
      .catch((err) => setBanner({ tone: "error", message: getApiErrorMessage(err, "Failed to load courses") }))
      .finally(() => setLoading(false))
  }, [filter])

  useEffect(() => {
    load()
  }, [load])

  const filtered = courses.filter((c) => {
    if (!q.trim()) return true
    const needle = q.trim().toLowerCase()
    return (
      (c.title || "").toLowerCase().includes(needle) ||
      (c.slug || "").toLowerCase().includes(needle) ||
      (c.category || "").toLowerCase().includes(needle)
    )
  })

  const runAction = async (fn, successMsg) => {
    setBusy(true)
    try {
      await fn()
      setBanner({ tone: "success", message: successMsg })
      load()
    } catch (err) {
      setBanner({ tone: "error", message: getApiErrorMessage(err) })
    } finally {
      setBusy(false)
    }
  }

  const submitReview = async () => {
    const { course, mode, note } = reviewModal
    if (!course) return
    await runAction(
      () =>
        mode === "approve"
          ? approveAdminCourse(course.slug, { note, publish: true })
          : rejectAdminCourse(course.slug, { note }),
      mode === "approve" ? `Approved and published ${course.title}.` : `Rejected ${course.title}.`
    )
    setReviewModal({ open: false, course: null, mode: "approve", note: "" })
  }

  const submitPricing = async (e) => {
    e.preventDefault()
    const c = pricingModal.course
    if (!c) return
    await runAction(
      () =>
        updateAdminCoursePricing(c.slug, {
          courseType: pricingModal.courseType,
          price: pricingModal.courseType === "PAID" ? Number(pricingModal.price) : 0,
          currency: pricingModal.currency,
          featuredPopular: pricingModal.featuredPopular,
        }),
      `Updated pricing for ${c.title}.`
    )
    setPricingModal({ open: false, course: null, courseType: "FREE", price: 0, currency: "INR", featuredPopular: false })
  }

  const submitAssign = async () => {
    if (!assignModal.course || !assignModal.trainerId) return
    await runAction(
      () => assignTrainerToCourse(assignModal.course.slug, Number(assignModal.trainerId)),
      `Assigned trainer to ${assignModal.course.title}.`
    )
    setAssignModal({ open: false, course: null, trainerId: "" })
  }

  return (
    <ManagementShell
      mode="admin"
      title="Courses & Approvals"
      subtitle="Review trainer submissions, manage publishing, pricing, and trainer assignments."
      actions={
        <Link
          to="/trainer/courses/new"
          className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700"
        >
          + Create Course
        </Link>
      }
    >
      <Banner tone={banner.tone} message={banner.message} onDismiss={() => setBanner({ tone: "info", message: "" })} />

      <Panel>
        <div className="mb-4 flex flex-wrap gap-3">
          <input
            type="search"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Search courses by title, slug, or category..."
            className="cv-input !py-2 flex-1 min-w-[220px]"
          />
          <select value={filter} onChange={(e) => setFilter(e.target.value)} className="cv-input !py-2 w-48">
            <option value="ALL">All Courses</option>
            <option value="PENDING_REVIEW">Pending Approval</option>
            <option value="PUBLISHED">Published</option>
            <option value="DRAFT">Draft</option>
            <option value="REJECTED">Rejected</option>
            <option value="ARCHIVED">Archived</option>
          </select>
        </div>

        {loading ? (
          <TableSkeleton rows={6} />
        ) : filtered.length === 0 ? (
          <EmptyState title="No courses match this filter" />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="text-left text-xs uppercase text-[var(--cv-muted)] border-b border-[var(--cv-border)]">
                  <th className="py-2.5 pr-3">Course</th>
                  <th className="py-2.5 pr-3">Status</th>
                  <th className="py-2.5 pr-3">Approval</th>
                  <th className="py-2.5 pr-3">Pricing</th>
                  <th className="py-2.5 pr-3">Students</th>
                  <th className="py-2.5 pr-3">Owner / Assigned</th>
                  <th className="py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--cv-border)]">
                {filtered.map((c) => (
                  <tr key={c.slug}>
                    <td className="py-2.5 pr-3 min-w-[200px]">
                      <p className="font-semibold text-[var(--cv-text)]">{c.title}</p>
                      <p className="text-xs text-[var(--cv-muted)]">{c.category} · {c.slug}</p>
                    </td>
                    <td className="py-2.5 pr-3"><StatusBadge value={c.status} /></td>
                    <td className="py-2.5 pr-3"><StatusBadge value={c.approvalStatus} /></td>
                    <td className="py-2.5 pr-3 whitespace-nowrap">
                      <StatusBadge value={c.courseType} />{" "}
                      {c.courseType === "PAID" && (
                        <span className="text-xs text-[var(--cv-text)]">{c.currency} {c.price}</span>
                      )}
                    </td>
                    <td className="py-2.5 pr-3 tabular-nums text-[var(--cv-text)]">{c.enrolledStudents ?? 0}</td>
                    <td className="py-2.5 pr-3 text-xs text-[var(--cv-muted)]">
                      {c.owner || "Platform"}
                      {c.assignedTrainers?.length ? ` (+${c.assignedTrainers.length})` : ""}
                    </td>
                    <td className="py-2.5 text-right whitespace-nowrap space-x-2">
                      {c.approvalStatus === "PENDING_REVIEW" && (
                        <>
                          <button
                            type="button"
                            onClick={() => setReviewModal({ open: true, course: c, mode: "approve", note: "" })}
                            className="text-xs font-semibold text-emerald-700 dark:text-emerald-400 hover:underline"
                          >
                            Approve
                          </button>
                          <button
                            type="button"
                            onClick={() => setReviewModal({ open: true, course: c, mode: "reject", note: "" })}
                            className="text-xs font-semibold text-red-600 dark:text-red-400 hover:underline"
                          >
                            Reject
                          </button>
                        </>
                      )}
                      <Link to={`/trainer/courses/${c.slug}/curriculum`} className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline">
                        Curriculum
                      </Link>
                      <button
                        type="button"
                        onClick={() =>
                          setPricingModal({
                            open: true,
                            course: c,
                            courseType: c.courseType || "FREE",
                            price: c.price || 0,
                            currency: c.currency || "INR",
                            featuredPopular: Boolean(c.featuredPopular),
                          })
                        }
                        className="text-xs font-medium text-[var(--cv-muted)] hover:text-[var(--cv-text)]"
                      >
                        Pricing
                      </button>
                      <button
                        type="button"
                        onClick={() => setAssignModal({ open: true, course: c, trainerId: "" })}
                        className="text-xs font-medium text-[var(--cv-muted)] hover:text-[var(--cv-text)]"
                      >
                        Assign
                      </button>
                      {!c.archived ? (
                        <>
                          <button
                            type="button"
                            onClick={() =>
                              runAction(
                                () => publishAdminCourse(c.slug, !c.published),
                                `${c.title} ${c.published ? "unpublished" : "published"}.`
                              )
                            }
                            className="text-xs font-medium text-[var(--cv-muted)] hover:text-[var(--cv-text)]"
                          >
                            {c.published ? "Unpublish" : "Publish"}
                          </button>
                          <button
                            type="button"
                            onClick={() => setDeleteTarget(c)}
                            className="text-xs font-medium text-red-600 dark:text-red-400 hover:underline"
                          >
                            Archive
                          </button>
                        </>
                      ) : (
                        <button
                          type="button"
                          onClick={() =>
                            runAction(() => archiveAdminCourse(c.slug, false), `Restored ${c.title}.`)
                          }
                          className="text-xs font-medium text-emerald-700 dark:text-emerald-400 hover:underline"
                        >
                          Restore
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

      {/* Review Modal */}
      <Modal
        open={reviewModal.open}
        title={`${reviewModal.mode === "approve" ? "Approve" : "Reject"} · ${reviewModal.course?.title || ""}`}
        onClose={() => setReviewModal({ open: false, course: null, mode: "approve", note: "" })}
      >
        <div className="space-y-3 text-sm">
          <p className="text-[var(--cv-muted)]">
            {reviewModal.mode === "approve"
              ? "Approving will publish this course immediately for students."
              : "Rejecting will unpublish this course and record your feedback for the trainer."}
          </p>
          <textarea
            rows={3}
            placeholder="Optional review note..."
            value={reviewModal.note}
            onChange={(e) => setReviewModal({ ...reviewModal, note: e.target.value })}
            className="cv-input !py-2 w-full"
          />
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setReviewModal({ open: false, course: null, mode: "approve", note: "" })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">
              Cancel
            </button>
            <button
              type="button"
              disabled={busy}
              onClick={submitReview}
              className={`rounded-xl px-4 py-2 text-sm font-semibold text-white disabled:opacity-50 ${
                reviewModal.mode === "approve" ? "bg-emerald-600" : "bg-red-600"
              }`}
            >
              {busy ? "Saving..." : reviewModal.mode === "approve" ? "Approve & Publish" : "Reject Course"}
            </button>
          </div>
        </div>
      </Modal>

      {/* Pricing Modal */}
      <Modal
        open={pricingModal.open}
        title={`Pricing · ${pricingModal.course?.title || ""}`}
        onClose={() => setPricingModal({ open: false, course: null, courseType: "FREE", price: 0, currency: "INR", featuredPopular: false })}
      >
        <form onSubmit={submitPricing} className="space-y-3 text-sm">
          <div>
            <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Type</label>
            <select
              value={pricingModal.courseType}
              onChange={(e) => setPricingModal({ ...pricingModal, courseType: e.target.value })}
              className="cv-input !py-2 w-full"
            >
              <option value="FREE">FREE</option>
              <option value="PAID">PAID</option>
            </select>
          </div>
          {pricingModal.courseType === "PAID" && (
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Price</label>
                <input
                  required
                  min={1}
                  type="number"
                  value={pricingModal.price}
                  onChange={(e) => setPricingModal({ ...pricingModal, price: e.target.value })}
                  className="cv-input !py-2 w-full"
                />
              </div>
              <div>
                <label className="block text-xs font-medium text-[var(--cv-muted)] mb-1">Currency</label>
                <input
                  value={pricingModal.currency}
                  onChange={(e) => setPricingModal({ ...pricingModal, currency: e.target.value })}
                  className="cv-input !py-2 w-full"
                />
              </div>
            </div>
          )}
          <label className="flex items-center gap-2 text-sm text-[var(--cv-text)]">
            <input
              type="checkbox"
              checked={pricingModal.featuredPopular}
              onChange={(e) => setPricingModal({ ...pricingModal, featuredPopular: e.target.checked })}
              className="accent-emerald-600"
            />
            Feature in Popular Courses
          </label>
          <div className="pt-2 flex justify-end gap-2">
            <button type="button" onClick={() => setPricingModal({ open: false, course: null, courseType: "FREE", price: 0, currency: "INR", featuredPopular: false })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">
              Cancel
            </button>
            <button type="submit" disabled={busy} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white">
              Save Pricing
            </button>
          </div>
        </form>
      </Modal>

      {/* Assign Trainer Modal */}
      <Modal
        open={assignModal.open}
        title={`Assign Trainer · ${assignModal.course?.title || ""}`}
        onClose={() => setAssignModal({ open: false, course: null, trainerId: "" })}
      >
        <div className="space-y-3 text-sm">
          <select
            value={assignModal.trainerId}
            onChange={(e) => setAssignModal({ ...assignModal, trainerId: e.target.value })}
            className="cv-input !py-2 w-full"
          >
            <option value="">Select a trainer...</option>
            {trainers.map((t) => (
              <option key={t.id} value={t.id}>
                {t.fullName || t.username} (@{t.username})
              </option>
            ))}
          </select>
          <div className="flex justify-end gap-2">
            <button type="button" onClick={() => setAssignModal({ open: false, course: null, trainerId: "" })} className="rounded-xl border border-[var(--cv-border)] px-4 py-2 text-sm">
              Cancel
            </button>
            <button type="button" disabled={!assignModal.trainerId || busy} onClick={submitAssign} className="rounded-xl bg-emerald-600 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">
              Assign Trainer
            </button>
          </div>
        </div>
      </Modal>

      <ConfirmModal
        open={Boolean(deleteTarget)}
        title="Archive course (soft delete)"
        message={`Archive "${deleteTarget?.title}"? Enrollments, progress, and certificates are preserved safely and the course can be restored later.`}
        confirmLabel="Archive"
        danger
        busy={busy}
        onCancel={() => setDeleteTarget(null)}
        onConfirm={async () => {
          const target = deleteTarget
          setDeleteTarget(null)
          await runAction(() => deleteAdminCourse(target.slug), `Archived ${target.title}.`)
        }}
      />
    </ManagementShell>
  )
}
