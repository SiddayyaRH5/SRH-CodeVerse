import axiosInstance from "./axiosInstance"

/** Authenticated call to the backend-owned Gemini mentor integration. */
export const askMentor = (payload) =>
  axiosInstance.post("/ai/mentor/chat", payload, { skipCache: true })

/** Non-secret backend configuration flags used to drive honest UI states. */
export const getMentorStatus = () =>
  axiosInstance.get("/ai/mentor/status", { skipCache: true })
