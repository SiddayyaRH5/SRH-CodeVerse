import axiosInstance from "./axiosInstance"

export const listResumes = () => axiosInstance.get("/student/resumes")

export const uploadResume = (file, label) => {
  const form = new FormData()
  form.append("file", file)
  if (label) form.append("label", label)
  return axiosInstance.post("/student/resumes", form, {
    headers: { "Content-Type": "multipart/form-data" },
  })
}

export const deleteResume = (resumeId) =>
  axiosInstance.delete(`/student/resumes/${resumeId}`)

export const downloadResume = (resumeId) =>
  axiosInstance.get(`/student/resumes/${resumeId}/download`, {
    responseType: "blob",
    skipCache: true,
  })
