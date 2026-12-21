import axiosInstance from "./axiosInstance"

// Administrator Console API. Enforced server-side for ADMIN, ORG_ADMIN, SUPER_ADMIN.
export const getAdminDashboard = () => axiosInstance.get("/admin/dashboard")
export const getAdminAnalytics = () => axiosInstance.get("/admin/analytics")
export const getAdminJobAnalytics = () => axiosInstance.get("/admin/jobs/analytics")

// Students
export const listAdminStudents = (params) => axiosInstance.get("/admin/students", { params })
export const getAdminStudent = (id) => axiosInstance.get(`/admin/students/${id}`)
export const createAdminStudent = (data) => axiosInstance.post("/admin/students", data)
export const updateAdminStudent = (id, data) => axiosInstance.put(`/admin/students/${id}`, data)
export const updateAdminStudentStatus = (id, status) =>
  axiosInstance.patch(`/admin/students/${id}/status`, { status })

// Trainers
export const listAdminTrainers = (params) => axiosInstance.get("/admin/trainers", { params })
export const getAdminTrainer = (id) => axiosInstance.get(`/admin/trainers/${id}`)
export const createAdminTrainer = (data) => axiosInstance.post("/admin/trainers", data)
export const updateAdminTrainer = (id, data) => axiosInstance.put(`/admin/trainers/${id}`, data)
export const updateAdminTrainerStatus = (id, status) =>
  axiosInstance.patch(`/admin/trainers/${id}/status`, { status })
export const getTrainerPermissions = (id) => axiosInstance.get(`/admin/trainers/${id}/permissions`)
export const updateTrainerPermissions = (id, data) =>
  axiosInstance.put(`/admin/trainers/${id}/permissions`, data)
export const getAdminTrainerCourses = (id) => axiosInstance.get(`/admin/trainers/${id}/courses`)
export const assignTrainerToCourse = (slug, trainerId) =>
  axiosInstance.post(`/admin/courses/${slug}/trainers`, { trainerId })
export const removeTrainerFromCourse = (slug, trainerId) =>
  axiosInstance.delete(`/admin/courses/${slug}/trainers/${trainerId}`)

// Trainer Invitations
export const listTrainerInvitations = () => axiosInstance.get("/admin/trainer-invitations")
export const createTrainerInvitation = (data) =>
  axiosInstance.post("/admin/trainer-invitations", data)
export const revokeTrainerInvitation = (id) =>
  axiosInstance.post(`/admin/trainer-invitations/${id}/revoke`)
export const validateTrainerInvitation = (token) =>
  axiosInstance.get("/auth/trainer-invitations/validate", { params: { token }, skipCache: true })
export const acceptTrainerInvitation = (data) =>
  axiosInstance.post("/auth/trainer-invitations/accept", data)

// Courses Admin & Approvals
export const listAdminCourses = (params) => axiosInstance.get("/admin/courses", { params })
export const approveAdminCourse = (slug, data) =>
  axiosInstance.post(`/admin/courses/${slug}/approve`, data || {})
export const rejectAdminCourse = (slug, data) =>
  axiosInstance.post(`/admin/courses/${slug}/reject`, data || {})
export const publishAdminCourse = (slug, published) =>
  axiosInstance.patch(`/admin/courses/${slug}/publish`, null, { params: { published } })
export const archiveAdminCourse = (slug, archived) =>
  axiosInstance.patch(`/admin/courses/${slug}/archive`, null, { params: { archived } })
export const deleteAdminCourse = (slug) => axiosInstance.delete(`/admin/courses/${slug}`)
export const updateAdminCoursePricing = (slug, data) =>
  axiosInstance.patch(`/admin/courses/${slug}/pricing`, data)

// Course Categories
export const listCourseCategories = () => axiosInstance.get("/admin/course-categories")
export const createCourseCategory = (data) => axiosInstance.post("/admin/course-categories", data)
export const updateCourseCategory = (id, data) =>
  axiosInstance.put(`/admin/course-categories/${id}`, data)
export const deleteCourseCategory = (id) => axiosInstance.delete(`/admin/course-categories/${id}`)

// Job Categories
export const listJobCategories = () => axiosInstance.get("/admin/job-categories")
export const createJobCategory = (data) => axiosInstance.post("/admin/job-categories", data)
export const updateJobCategory = (id, data) => axiosInstance.put(`/admin/job-categories/${id}`, data)
export const deleteJobCategory = (id) => axiosInstance.delete(`/admin/job-categories/${id}`)

// Companies
export const listCompanies = () => axiosInstance.get("/admin/companies")
export const createCompany = (data) => axiosInstance.post("/admin/companies", data)
export const updateCompany = (id, data) => axiosInstance.put(`/admin/companies/${id}`, data)
export const deleteCompany = (id) => axiosInstance.delete(`/admin/companies/${id}`)

// Announcements & Broadcast Notifications
export const listAdminAnnouncements = () => axiosInstance.get("/admin/announcements")
export const createAdminAnnouncement = (data) => axiosInstance.post("/admin/announcements", data)
export const updateAdminAnnouncement = (id, data) =>
  axiosInstance.put(`/admin/announcements/${id}`, data)
export const deleteAdminAnnouncement = (id) => axiosInstance.delete(`/admin/announcements/${id}`)
export const broadcastNotification = (data) =>
  axiosInstance.post("/admin/notifications/broadcast", data)

// Audit Logs & Settings
export const listAuditLogs = (params) => axiosInstance.get("/admin/audit-logs", { params })
export const listPlatformSettings = () => axiosInstance.get("/admin/settings")
export const savePlatformSetting = (data) => axiosInstance.put("/admin/settings", data)
