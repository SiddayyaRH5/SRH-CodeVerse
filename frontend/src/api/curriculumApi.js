import axiosInstance from "./axiosInstance"

// Trainer curriculum builder. Ownership is enforced by the backend from the JWT.
const base = (slug) => `/trainer/courses/${slug}/curriculum`

export const getCurriculum = (slug) => axiosInstance.get(base(slug))

export const createModule = (slug, data) => axiosInstance.post(`${base(slug)}/modules`, data)
export const updateModule = (slug, moduleId, data) => axiosInstance.put(`${base(slug)}/modules/${moduleId}`, data)
export const deleteModule = (slug, moduleId) => axiosInstance.delete(`${base(slug)}/modules/${moduleId}`)

export const createLesson = (slug, data) => axiosInstance.post(`${base(slug)}/lessons`, data)
export const updateLesson = (slug, lessonId, data) => axiosInstance.put(`${base(slug)}/lessons/${lessonId}`, data)
export const updateLessonVideo = (slug, lessonId, data) =>
  axiosInstance.put(`${base(slug)}/lessons/${lessonId}/video`, data)
export const deleteLesson = (slug, lessonId) => axiosInstance.delete(`${base(slug)}/lessons/${lessonId}`)

export const reorderCurriculum = (slug, data) => axiosInstance.put(`${base(slug)}/reorder`, data)
