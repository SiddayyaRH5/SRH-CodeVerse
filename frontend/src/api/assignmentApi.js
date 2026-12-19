import axiosInstance from "./axiosInstance"

// Trainer assignment management (course ownership enforced by the backend).
const trainerBase = (slug) => `/trainer/courses/${slug}/assignments`
// Student assignment workspace (enrollment enforced by the backend).
const studentBase = (slug) => `/courses/${slug}/assignments`

export const listTrainerAssignments = (slug) =>
  axiosInstance.get(trainerBase(slug), { skipCache: true })
export const getTrainerAssignment = (slug, assignmentId) =>
  axiosInstance.get(`${trainerBase(slug)}/${assignmentId}`, { skipCache: true })
export const createTrainerAssignment = (slug, data) =>
  axiosInstance.post(trainerBase(slug), data)
export const updateTrainerAssignment = (slug, assignmentId, data) =>
  axiosInstance.put(`${trainerBase(slug)}/${assignmentId}`, data)
export const publishTrainerAssignment = (slug, assignmentId, published) =>
  axiosInstance.patch(`${trainerBase(slug)}/${assignmentId}/publish`, null, { params: { published } })
export const archiveTrainerAssignment = (slug, assignmentId) =>
  axiosInstance.delete(`${trainerBase(slug)}/${assignmentId}`)

export const listAssignmentSubmissions = (slug, assignmentId, params) =>
  axiosInstance.get(`${trainerBase(slug)}/${assignmentId}/submissions`, { params, skipCache: true })
export const getAssignmentSubmission = (slug, assignmentId, submissionId) =>
  axiosInstance.get(`${trainerBase(slug)}/${assignmentId}/submissions/${submissionId}`, { skipCache: true })
export const gradeAssignmentSubmission = (slug, assignmentId, submissionId, data) =>
  axiosInstance.post(`${trainerBase(slug)}/${assignmentId}/submissions/${submissionId}/grade`, data)

export const listStudentAssignments = (slug) =>
  axiosInstance.get(studentBase(slug), { skipCache: true })
export const getStudentAssignment = (slug, assignmentId) =>
  axiosInstance.get(`${studentBase(slug)}/${assignmentId}`, { skipCache: true })
export const submitStudentAssignment = (slug, assignmentId, data) =>
  axiosInstance.post(`${studentBase(slug)}/${assignmentId}/submissions`, data)
export const getMyAssignmentSubmissions = (slug, assignmentId) =>
  axiosInstance.get(`${studentBase(slug)}/${assignmentId}/my-submission`, { skipCache: true })
