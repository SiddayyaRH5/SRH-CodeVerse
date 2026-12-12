import axiosInstance from "./axiosInstance"

const trainerBase = (slug) => `/trainer/courses/${slug}/assessments`
const studentBase = (slug) => `/courses/${slug}/assessments`

// Trainer assessment management (course ownership enforced by the backend).
export const listTrainerAssessments = (slug) => axiosInstance.get(trainerBase(slug), { skipCache: true })
export const createTrainerAssessment = (slug, data) => axiosInstance.post(trainerBase(slug), data)
export const updateTrainerAssessment = (slug, id, data) => axiosInstance.put(`${trainerBase(slug)}/${id}`, data)
export const publishTrainerAssessment = (slug, id, published) =>
  axiosInstance.patch(`${trainerBase(slug)}/${id}/publish`, null, { params: { published } })
export const archiveTrainerAssessment = (slug, id) => axiosInstance.delete(`${trainerBase(slug)}/${id}`)
export const releaseAssessmentResults = (slug, id, released) =>
  axiosInstance.patch(`${trainerBase(slug)}/${id}/results/release`, null, { params: { released } })

export const listAssessmentQuestions = (slug, id) =>
  axiosInstance.get(`${trainerBase(slug)}/${id}/questions`, { skipCache: true })
export const addAssessmentQuestion = (slug, id, data) =>
  axiosInstance.post(`${trainerBase(slug)}/${id}/questions`, data)
export const updateAssessmentQuestion = (slug, id, questionId, data) =>
  axiosInstance.put(`${trainerBase(slug)}/${id}/questions/${questionId}`, data)
export const deleteAssessmentQuestion = (slug, id, questionId) =>
  axiosInstance.delete(`${trainerBase(slug)}/${id}/questions/${questionId}`)
export const reorderAssessmentQuestions = (slug, id, questionIds) =>
  axiosInstance.put(`${trainerBase(slug)}/${id}/questions/reorder`, { questionIds })
export const addQuestionFromBank = (slug, id, bankItemId) =>
  axiosInstance.post(`${trainerBase(slug)}/${id}/questions/from-bank/${bankItemId}`)

export const getAssessmentResults = (slug, id) =>
  axiosInstance.get(`${trainerBase(slug)}/${id}/results`, { skipCache: true })
export const listAssessmentAttempts = (slug, id) =>
  axiosInstance.get(`${trainerBase(slug)}/${id}/attempts`, { skipCache: true })
export const gradeAssessmentAnswer = (slug, id, attemptId, questionId, data) =>
  axiosInstance.post(`${trainerBase(slug)}/${id}/attempts/${attemptId}/answers/${questionId}/grade`, data)

export const listQuestionBank = () => axiosInstance.get("/trainer/question-bank", { skipCache: true })
export const createQuestionBankItem = (data) => axiosInstance.post("/trainer/question-bank", data)
export const deleteQuestionBankItem = (bankItemId) => axiosInstance.delete(`/trainer/question-bank/${bankItemId}`)

// Student assessment workspace (enrollment enforced by the backend).
export const listStudentAssessments = (slug) => axiosInstance.get(studentBase(slug), { skipCache: true })
export const getStudentAssessment = (slug, id) => axiosInstance.get(`${studentBase(slug)}/${id}`, { skipCache: true })
export const startAssessmentAttempt = (slug, id) => axiosInstance.post(`${studentBase(slug)}/${id}/attempts`)
export const getAssessmentAttempt = (slug, id, attemptId) =>
  axiosInstance.get(`${studentBase(slug)}/${id}/attempts/${attemptId}`, { skipCache: true })
export const saveAssessmentAnswer = (slug, id, attemptId, data) =>
  axiosInstance.put(`${studentBase(slug)}/${id}/attempts/${attemptId}/answers`, data)
export const submitAssessmentAttempt = (slug, id, attemptId) =>
  axiosInstance.post(`${studentBase(slug)}/${id}/attempts/${attemptId}/submit`)
export const getStudentAssessmentResults = (slug, id) =>
  axiosInstance.get(`${studentBase(slug)}/${id}/results`, { skipCache: true })
