import axiosInstance from "./axiosInstance"

/** Authenticated call to the backend-owned Gemini mentor integration. */
export const askMentor = (payload) =>
  axiosInstance.post("/ai/mentor/chat", payload, { skipCache: true })

/**
 * Hybrid mentor request. The backend chooses a live provider only when one is
 * configured and the user consented; otherwise it returns a built-in FAQ answer.
 */
export const askHybridMentor = (payload) =>
  axiosInstance.post("/ai/mentor/ask", payload, { skipCache: true })

/** Non-secret backend configuration flags used to drive honest UI states. */
export const getMentorStatus = () =>
  axiosInstance.get("/ai/mentor/status", { skipCache: true })

/** Curated FAQ categories and suggested questions (no external API required). */
export const getMentorTopics = (params) =>
  axiosInstance.get("/ai/mentor/topics", { params, skipCache: true })
