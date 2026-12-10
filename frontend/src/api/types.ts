export type UserRole = 'ADMIN' | 'OPERATOR' | 'VIEWER'
export type SessionState =
  | 'ACTIVE'
  | 'PASSWORD_CHANGE_REQUIRED'
  | 'MFA_ENROLLMENT_REQUIRED'
  | 'MFA_CHALLENGE_REQUIRED'

export interface User {
  id: string
  email: string
  displayName: string
  role: UserRole
  active: boolean
  mfaEnabled: boolean
  mustChangePassword: boolean
  createdAt: string
  updatedAt: string
  version: number
}

export interface SecurityWarnings {
  singleOperatorModeEnabled: boolean
}

export interface LoginResponse {
  state: SessionState
  user: User
  securityWarnings: SecurityWarnings
}

export interface MeResponse {
  user: User
  sessionState: SessionState
  sessionExpiresAt: string | null
  securityWarnings: SecurityWarnings
}

export interface UserListResponse {
  items: User[]
  page: number
  size: number
  total: number
}

export interface UserCreateResponse {
  user: User
  temporaryPassword: string
}

export interface Settings {
  singleOperatorMode: boolean
  mfaRequiredForPrivilegedRoles: boolean
  auditRetentionDays: number
  checkRetentionDays: number
  findingStaleAfterSeconds: number
  findingRetentionDays: number
  sbomStaleAfterSeconds: number
  ephemeralResourceRetentionDays: number
  pushReportingIntervalSeconds: number | null
  installationCompletedAt: string
  updatedByUserId: string | null
  updatedAt: string
  version: number
}

export interface AuditEvent {
  id: string
  occurredAt: string
  correlationId: string
  actorType: 'USER' | 'SERVICE' | 'SYSTEM' | 'UNAUTHENTICATED'
  actorUserId: string | null
  action: string
  severity: 'INFO' | 'WARNING' | 'HIGH' | 'CRITICAL'
  targetType: string | null
  targetId: string | null
  outcome: 'SUCCESS' | 'DENIED' | 'FAILURE'
  singleOperatorOverride: boolean
  details: Record<string, unknown>
}

export interface AuditEventPage {
  items: AuditEvent[]
  page: number
  size: number
  total: number
}

export interface MfaEnrollmentStart {
  secret: string
  otpauthUri: string
  expiresAt: string
}
