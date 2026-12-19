import axiosInstance from "./axiosInstance"

export const listAdminJobs = (params = {}) => axiosInstance.get("/admin/jobs", { params })

export const getAdminJob = (jobId) => axiosInstance.get(`/admin/jobs/${jobId}`)

export const createJob = (payload) => axiosInstance.post("/admin/jobs", payload)

export const updateJob = (jobId, payload) => axiosInstance.put(`/admin/jobs/${jobId}`, payload)

export const updateJobStatus = (jobId, status) =>
  axiosInstance.patch(`/admin/jobs/${jobId}/status`, { status })

export const listApplications = (jobId, params = {}) =>
  axiosInstance.get(`/admin/jobs/${jobId}/applications`, { params })

export const getApplication = (jobId, applicationId) =>
  axiosInstance.get(`/admin/jobs/${jobId}/applications/${applicationId}`)

export const updateApplicationStatus = (jobId, applicationId, payload) =>
  axiosInstance.patch(`/admin/jobs/${jobId}/applications/${applicationId}/status`, payload)

export const updateApplicationNotes = (jobId, applicationId, notes) =>
  axiosInstance.patch(`/admin/jobs/${jobId}/applications/${applicationId}/notes`, { notes })

export const scheduleInterview = (jobId, applicationId, payload) =>
  axiosInstance.post(`/admin/jobs/${jobId}/applications/${applicationId}/interviews`, payload)

export const updateInterview = (jobId, applicationId, interviewId, payload) =>
  axiosInstance.patch(
    `/admin/jobs/${jobId}/applications/${applicationId}/interviews/${interviewId}`,
    payload,
  )

export const exportApplications = (jobId, status) =>
  axiosInstance.get(`/admin/jobs/${jobId}/applications/export`, {
    params: status ? { status } : {},
    responseType: "blob",
    skipCache: true,
  })
