import axiosInstance from "./axiosInstance"

// Public trainer application endpoints (no account is created until an admin approves).
export const submitTrainerApplication = (data) =>
  axiosInstance.post("/auth/trainer-applications", data, { skipCache: true })

export const getTrainerApplicationStatus = (id, email) =>
  axiosInstance.get("/auth/trainer-applications/status", {
    params: { id, email },
    skipCache: true,
  })

// Administrator-only review endpoints.
export const listTrainerApplications = (status) =>
  axiosInstance.get("/admin/trainer-applications", {
    params: status ? { status } : {},
    skipCache: true,
  })

export const approveTrainerApplication = (id, note) =>
  axiosInstance.put(`/admin/trainer-applications/${id}/approve`, { note })

export const rejectTrainerApplication = (id, note) =>
  axiosInstance.put(`/admin/trainer-applications/${id}/reject`, { note })
