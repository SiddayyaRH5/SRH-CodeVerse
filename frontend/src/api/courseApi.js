import axiosInstance from './axiosInstance'

export const getCourses = (config) => axiosInstance.get('/courses', config)
export const getCoursesPaged = (params = {}, config = {}) =>
  axiosInstance.get('/courses/paged', { ...config, params })
export const getCourse = (slug, config) => axiosInstance.get(`/courses/${slug}`, config)
export const getCourseProblems = (slug, config) => axiosInstance.get(`/courses/${slug}/problems`, config)
export const updateCourseProgress = (slug, lessonId, completed) =>
  axiosInstance.post(`/courses/${slug}/progress`, { lessonId, completed })
export const getCourseProblem = (slug, problemId, config) =>
  axiosInstance.get(`/courses/${slug}/problems/${problemId}`, config)
export const getCourseLessons = (slug, config) => axiosInstance.get(`/courses/${slug}/lessons`, config)

/** Free-course enrollment. Paid courses are rejected unless already entitled. */
export const enrollCourse = (slug) => axiosInstance.post(`/courses/${slug}/enroll`)

/**
 * Authenticated payment calls. The server computes and verifies the payable
 * amount; the browser only sends identifiers and the gateway signature.
 */
export const createPaymentOrder = (slug) =>
  axiosInstance.post('/payments/orders', { slug })

export const verifyPayment = (orderId, paymentId, signature) =>
  axiosInstance.post('/payments/verify', { orderId, paymentId, signature })
