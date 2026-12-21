import axiosInstance from "./axiosInstance"

// Trainer course management. Ownership is enforced by the backend from the JWT.
export const listTrainerCourses = (params) =>
  axiosInstance.get("/trainer/courses", { params })

export const getTrainerCourse = (slug) =>
  axiosInstance.get(`/trainer/courses/${slug}`)

export const createTrainerCourse = (data) =>
  axiosInstance.post("/trainer/courses", data)

export const updateTrainerCourse = (slug, data) =>
  axiosInstance.put(`/trainer/courses/${slug}`, data)

export const publishTrainerCourse = (slug, published) =>
  axiosInstance.patch(`/trainer/courses/${slug}/publish`, null, { params: { published } })

export const archiveTrainerCourse = (slug, archived) =>
  axiosInstance.patch(`/trainer/courses/${slug}/archive`, null, { params: { archived } })

export const deleteTrainerCourse = (slug) =>
  axiosInstance.delete(`/trainer/courses/${slug}`)

// Trainer Studio overview & permissions
export const getTrainerDashboardOverview = () =>
  axiosInstance.get("/trainer/dashboard/overview")

// Course preview
export const getTrainerCoursePreview = (slug) =>
  axiosInstance.get(`/trainer/courses/${slug}/preview`)

// Course Problems CRUD
export const listCourseProblems = (slug) =>
  axiosInstance.get(`/trainer/courses/${slug}/problems`)
export const createCourseProblem = (slug, data) =>
  axiosInstance.post(`/trainer/courses/${slug}/problems`, data)
export const updateCourseProblem = (slug, id, data) =>
  axiosInstance.put(`/trainer/courses/${slug}/problems/${id}`, data)
export const deleteCourseProblem = (slug, id) =>
  axiosInstance.delete(`/trainer/courses/${slug}/problems/${id}`)

// Course Projects CRUD
export const listCourseProjects = (slug) =>
  axiosInstance.get(`/trainer/courses/${slug}/projects`)
export const createCourseProject = (slug, data) =>
  axiosInstance.post(`/trainer/courses/${slug}/projects`, data)
export const updateCourseProject = (slug, id, data) =>
  axiosInstance.put(`/trainer/courses/${slug}/projects/${id}`, data)
export const deleteCourseProject = (slug, id) =>
  axiosInstance.delete(`/trainer/courses/${slug}/projects/${id}`)

// Course Resources CRUD
export const listCourseResources = (slug) =>
  axiosInstance.get(`/trainer/courses/${slug}/resources`)
export const createCourseResource = (slug, data) =>
  axiosInstance.post(`/trainer/courses/${slug}/resources`, data)
export const updateCourseResource = (slug, id, data) =>
  axiosInstance.put(`/trainer/courses/${slug}/resources/${id}`, data)
export const deleteCourseResource = (slug, id) =>
  axiosInstance.delete(`/trainer/courses/${slug}/resources/${id}`)

// Course Announcements CRUD
export const listCourseAnnouncements = (slug) =>
  axiosInstance.get(`/trainer/courses/${slug}/announcements`)
export const createCourseAnnouncement = (slug, data) =>
  axiosInstance.post(`/trainer/courses/${slug}/announcements`, data)
export const updateCourseAnnouncement = (slug, id, data) =>
  axiosInstance.put(`/trainer/courses/${slug}/announcements/${id}`, data)
export const deleteCourseAnnouncement = (slug, id) =>
  axiosInstance.delete(`/trainer/courses/${slug}/announcements/${id}`)

// Course Cohorts CRUD & Enrollments
export const listCourseCohorts = (slug) =>
  axiosInstance.get(`/trainer/courses/${slug}/cohorts`)
export const createCourseCohort = (slug, data) =>
  axiosInstance.post(`/trainer/courses/${slug}/cohorts`, data)
export const updateCourseCohort = (slug, cohortId, data) =>
  axiosInstance.put(`/trainer/courses/${slug}/cohorts/${cohortId}`, data)
export const deleteCourseCohort = (slug, cohortId) =>
  axiosInstance.delete(`/trainer/courses/${slug}/cohorts/${cohortId}`)
export const addStudentToCohort = (slug, cohortId, studentIdentifier) =>
  axiosInstance.post(`/trainer/courses/${slug}/cohorts/${cohortId}/students`, {
    username: studentIdentifier,
    email: studentIdentifier,
  })
export const removeStudentFromCohort = (slug, cohortId, studentId) =>
  axiosInstance.delete(`/trainer/courses/${slug}/cohorts/${cohortId}/students/${studentId}`)

// Permission-gated trainer jobs
export const listTrainerJobs = (params) => axiosInstance.get("/trainer/jobs", { params })
export const getTrainerJob = (id) => axiosInstance.get(`/trainer/jobs/${id}`)
export const createTrainerJob = (data) => axiosInstance.post("/trainer/jobs", data)
export const updateTrainerJob = (id, data) => axiosInstance.put(`/trainer/jobs/${id}`, data)
export const updateTrainerJobStatus = (id, status) =>
  axiosInstance.patch(`/trainer/jobs/${id}/status`, { status })

