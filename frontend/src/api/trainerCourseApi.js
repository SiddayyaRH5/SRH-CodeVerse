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
