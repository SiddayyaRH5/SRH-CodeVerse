import axiosInstance from "./axiosInstance"

/** Registration first step: backend returns 202 and sends a verification code. */
export const requestRegistrationOtp = (payload) =>
  axiosInstance.post("/auth/register", payload, { skipCache: true })

/** Registration verification: returns the existing AuthResponse on success. */
export const verifyRegistrationOtp = (payload) =>
  axiosInstance.post("/auth/otp/verify", payload, { skipCache: true })

export const resendRegistrationOtp = (payload) =>
  axiosInstance.post("/auth/otp/resend", payload, { skipCache: true })

export const initiateRecovery = (payload) =>
  axiosInstance.post("/auth/recovery/initiate", payload, { skipCache: true })

export const resendRecoveryOtp = (payload) =>
  axiosInstance.post("/auth/recovery/resend", payload, { skipCache: true })

export const completeRecovery = (payload) =>
  axiosInstance.post("/auth/recovery/complete", payload, { skipCache: true })

/** Safe message mapping. Backend errors use ApiError { success:false, message, timestamp }. */
export function mapOtpError(error) {
  const status = error?.response?.status
  const message = (error?.response?.data?.message || error?.message || "").toLowerCase()

  if (status === 429) return "Too many attempts or requests. Please wait before trying again."
  if (status === 503) {
    if (message.includes("email") || message.includes("configured")) {
      return "Email verification is not configured on the server yet. Please contact an administrator."
    }
    return "We couldn't deliver the email. Please try again shortly."
  }
  if (status === 409) return "That username or email is already registered. Please sign in instead."
  if (message.includes("expired")) return "This code has expired. Request a new one."
  if (message.includes("already been used") || message.includes("no longer valid")) {
    return "This code is no longer valid. Request a new one."
  }
  if (message.includes("incorrect")) return "That code is incorrect. Please check and try again."
  if (message.includes("wait before requesting")) {
    return "Please wait before requesting another code."
  }
  if (message.includes("too many verification emails")) {
    return "Too many verification emails were requested. Please try again later."
  }
  if (error?.code === "ECONNABORTED") return "The server is taking longer than expected. Please try again."
  if (!status) return "We couldn't reach the server. Check your connection and try again."
  return error?.response?.data?.message || "Something went wrong. Please try again."
}
