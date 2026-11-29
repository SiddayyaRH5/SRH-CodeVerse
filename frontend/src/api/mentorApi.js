import axiosInstance from "./axiosInstance"

/** Authenticated call to the backend-owned Gemini mentor integration. */
export const askMentor = (payload) =>
  axiosInstance.post("/ai/mentor/chat", payload, { skipCache: true })
