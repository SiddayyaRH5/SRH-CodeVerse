import axiosInstance from "./axiosInstance"

export const getCareerProfile = () => axiosInstance.get("/student/career-profile")

export const updateCareerProfile = (payload) =>
  axiosInstance.put("/student/career-profile", payload)
