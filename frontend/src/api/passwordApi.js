import { initiateRecovery, resendRecoveryOtp, completeRecovery } from "./otpApi"

/** Kept as a harmless alias for older imports; the backend now supports recovery. */
export const PASSWORD_RESET_UNAVAILABLE = "PASSWORD_RESET_UNAVAILABLE"

/** Step 1 of password recovery. The backend always returns a generic response. */
export async function requestPasswordReset(email) {
  const response = await initiateRecovery({ email })
  return { delivered: true, status: response.status, data: response.data }
}

export { resendRecoveryOtp, completeRecovery }
