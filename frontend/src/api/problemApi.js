import axiosInstance from "./axiosInstance"


// Student-facing
export const getProblems = (config) => axiosInstance.get("/problems", config)
export const getProblemsPaged = (params = {}, config = {}) =>
  axiosInstance.get("/problems/paged", { ...config, params })

// Trainer-facing
export const getTrainerProblems = (config) => axiosInstance.get("/trainer/problems", config)
export const getTrainerProblem = (id, config) => axiosInstance.get(`/trainer/problems/${id}`, config)
export const createProblem = (data) => axiosInstance.post("/trainer/problems", data)
export const updateProblem = (id, data) => axiosInstance.put(`/trainer/problems/${id}`, data)
export const deleteProblem = (id) => axiosInstance.delete(`/trainer/problems/${id}`)
export const getProblemDetail = (id, config) => axiosInstance.get(`/problems/${id}`, config)
export const getHint = (id, hintNumber, config) => axiosInstance.get(`/problems/${id}/hints/${hintNumber}`, config)
export const runCode = (id, code, language = "java") => axiosInstance.post(`/problems/${id}/run`, { code, language })
export const submitCode = (id, code, language = "java") => axiosInstance.post(`/problems/${id}/submit`, { code, language })
export const getMyLastCode = (id) => axiosInstance.get(`/problems/${id}/my-code`)

// Imported LeetCode starter snippets, visible examples, and judge readiness.
export const getImportedProblemData = (id) => axiosInstance.get(`/problems/${id}/imported-data`)
