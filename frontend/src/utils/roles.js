export const ROLES = Object.freeze({
  ADMIN: "ADMIN",
  TRAINER: "TRAINER",
  STUDENT: "STUDENT",
})

export const ADMIN_ROLES = Object.freeze([ROLES.ADMIN])
export const TRAINER_AND_ADMIN_ROLES = Object.freeze([ROLES.TRAINER, ROLES.ADMIN])
export const STUDENT_AND_TRAINER_ROLES = Object.freeze([ROLES.STUDENT, ROLES.TRAINER])

export function isAdminRole(role) {
  return role === ROLES.ADMIN
}
