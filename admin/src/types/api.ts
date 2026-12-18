export interface AuthSessionResponse {
  user: {
    id: string;
    email: string | null;
    displayName: string | null;
    preferredLocale: "fr-MA" | "ar-MA";
    status: "ACTIVE" | "SUSPENDED" | "ANONYMIZED";
  };
  accessToken: string;
  accessTokenExpiresIn: number;
  refreshToken: string;
  refreshTokenExpiresIn: number;
}

export interface AdminIdentity {
  userId: string;
  email: string;
  roles: Array<"USER" | "ADMIN">;
}

export interface ApiErrorBody {
  status?: number;
  message?: string;
  fieldErrors?: Record<string, string>;
}

export type UserStatus = "ACTIVE" | "SUSPENDED" | "ANONYMIZED";

export interface AdminUser {
  id: string;
  email: string | null;
  displayName: string | null;
  status: UserStatus;
  preferredLocale: "fr-MA" | "ar-MA";
  createdAt: string;
}

export type AdminUserDetail = AdminUser;

export interface PageMetadata {
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
}

export interface PageResponse<T> {
  content: T[];
  page: PageMetadata;
}

export type AdminLocale = "fr-MA" | "ar-MA";

export interface RegionTranslation {
  locale: AdminLocale;
  name: string;
}

export interface AdminLocationView {
  id: string;
  code: string;
  isActive: boolean;
  translations: RegionTranslation[];
}

export interface RegionWrite {
  code?: string;
  isActive?: boolean;
  translations?: RegionTranslation[];
}

export interface AdminCityView {
  id: string;
  regionId?: string;
  code: string;
  isActive: boolean;
  translations: RegionTranslation[];
}

export interface CityWrite {
  regionId: string;
  code?: string;
  isActive?: boolean;
  translations?: RegionTranslation[];
}

export interface OfficialEmergencySource {
  id: string;
  sourceName: string;
  authority: string;
  sourceUrl: string | null;
  officialReference: string | null;
  isActive: boolean;
  createdAt: string;
}

export interface OfficialSourceWrite {
  sourceName: string;
  authority: string;
  sourceUrl: string | null;
  officialReference: string | null;
  isActive: boolean;
}

export type PublicationStatus = "DRAFT" | "PUBLISHED" | "SUSPENDED" | "ARCHIVED";
export type ModerationStatus = "PENDING" | "APPROVED" | "REJECTED";
export type VerificationStatus = "UNVERIFIED" | "PENDING" | "VERIFIED" | "EXPIRED";

export interface AdminEmergencyContact {
  id: string;
  phoneNumber: string;
  publicationStatus: PublicationStatus;
  moderationStatus: ModerationStatus;
  verificationStatus: VerificationStatus;
  validUntil: string | null;
}

export interface EmergencyContactWrite {
  serviceId: string;
  regionId: string;
  cityId: string | null;
  phoneNumber: string;
}

export interface EmergencyServiceView {
  id: string;
  code: string;
  name: string;
  description: string | null;
}

export type EmergencyVerificationOutcome = "CONFIRMED" | "NOT_CONFIRMED" | "UNREACHABLE";

export interface EmergencyVerificationRequest {
  officialSourceId: string;
  outcome: EmergencyVerificationOutcome;
  checkedAt: string;
  validUntil: string;
  referenceNote?: string | null;
}

export interface EmergencyStatusChangeRequest {
  publicationStatus: PublicationStatus;
  moderationStatus: ModerationStatus;
  verificationStatus: VerificationStatus;
  reason: string;
}

export interface AdminStats {
  resourcesByStatus?: Record<string, number>;
  pendingProposals?: number;
  openReports?: number;
  emergencyContactsToVerify?: number;
}
