import axiosInstance from "./axiosInstance"

// Administrator-only automated job discovery controls.
export const getIngestionStatus = () =>
  axiosInstance.get("/admin/jobs/ingestion/status", { skipCache: true })

export const getIngestionRuns = () =>
  axiosInstance.get("/admin/jobs/ingestion/runs", { skipCache: true })

export const runIngestion = () => axiosInstance.post("/admin/jobs/ingestion/run")

export const retryIngestion = () => axiosInstance.post("/admin/jobs/ingestion/retry")

export const expireStaleJobs = () => axiosInstance.post("/admin/jobs/ingestion/expire")

export const getPostingSource = (jobId) =>
  axiosInstance.get(`/admin/jobs/ingestion/postings/${jobId}`, { skipCache: true })
