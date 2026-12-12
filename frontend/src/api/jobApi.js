import axiosInstance from "./axiosInstance"

export const listJobs = (params = {}) => axiosInstance.get("/jobs", { params })

export const getJob = (jobId) => axiosInstance.get(`/jobs/${jobId}`)

export const getEligibility = (jobId) => axiosInstance.get(`/jobs/${jobId}/eligibility`)

export const applyToJob = (jobId, payload) =>
  axiosInstance.post(`/jobs/${jobId}/applications`, payload)

export const getMyApplications = () => axiosInstance.get("/student/job-applications")

export const getMyApplication = (applicationId) =>
  axiosInstance.get(`/student/job-applications/${applicationId}`)

export const withdrawApplication = (applicationId, note) =>
  axiosInstance.patch(`/student/job-applications/${applicationId}/withdraw`, { note })

export const getCareerDashboard = () => axiosInstance.get("/student/job-dashboard")

export const getSavedJobs = () => axiosInstance.get("/student/saved-jobs")

export const saveJob = (jobId) => axiosInstance.post(`/student/saved-jobs/${jobId}`)

export const unsaveJob = (jobId) => axiosInstance.delete(`/student/saved-jobs/${jobId}`)
