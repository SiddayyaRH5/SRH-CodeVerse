import axiosInstance from "./axiosInstance"

// Course-scoped student management. Ownership is enforced by the backend from the JWT.
const base = (slug) => `/trainer/courses/${slug}/students`

export const listCourseStudents = (slug, params) =>
  axiosInstance.get(base(slug), { params, skipCache: true })

export const getStudentCourseProgress = (slug, studentId) =>
  axiosInstance.get(`${base(slug)}/${studentId}/progress`, { skipCache: true })

export const enrollCourseStudent = (slug, identifier) =>
  axiosInstance.post(base(slug), { identifier })

export const removeCourseStudent = (slug, studentId) =>
  axiosInstance.delete(`${base(slug)}/${studentId}`)

export const exportCourseStudents = (slug) =>
  axiosInstance.get(`${base(slug)}/export`, { responseType: "blob", skipCache: true })
