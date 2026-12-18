import type {
  AdminEmergencyContact,
  EmergencyContactWrite,
  EmergencyStatusChangeRequest,
  EmergencyServiceView,
  EmergencyVerificationRequest,
  ModerationStatus,
  PageResponse,
  PublicationStatus,
  VerificationStatus,
} from "../types/api";
import { apiRequest } from "./httpClient";

export type EmergencyContactSort = "createdAt,asc" | "createdAt,desc" | "validUntil,asc" | "validUntil,desc";

export interface AdminEmergencyContactFilters {
  page: number;
  size: number;
  sort: EmergencyContactSort;
  regionId?: string;
  serviceId?: string;
  publicationStatus?: PublicationStatus;
  moderationStatus?: ModerationStatus;
  verificationStatus?: VerificationStatus;
}

export function getAdminEmergencyContacts(filters: AdminEmergencyContactFilters): Promise<PageResponse<AdminEmergencyContact>> {
  const params = new URLSearchParams({
    page: String(filters.page),
    size: String(filters.size),
    sort: filters.sort,
  });
  if (filters.regionId) params.set("regionId", filters.regionId);
  if (filters.serviceId) params.set("serviceId", filters.serviceId);
  if (filters.publicationStatus) params.set("publicationStatus", filters.publicationStatus);
  if (filters.moderationStatus) params.set("moderationStatus", filters.moderationStatus);
  if (filters.verificationStatus) params.set("verificationStatus", filters.verificationStatus);
  return apiRequest<PageResponse<AdminEmergencyContact>>(`/admin/emergency/contacts?${params.toString()}`);
}

export function createAdminEmergencyContact(contact: EmergencyContactWrite): Promise<AdminEmergencyContact> {
  return apiRequest<AdminEmergencyContact>("/admin/emergency/contacts", {
    method: "POST",
    body: JSON.stringify(contact),
  });
}

export function updateAdminEmergencyContact(contactId: string, contact: EmergencyContactWrite): Promise<AdminEmergencyContact> {
  return apiRequest<AdminEmergencyContact>(`/admin/emergency/contacts/${encodeURIComponent(contactId)}`, {
    method: "PATCH",
    body: JSON.stringify(contact),
  });
}

export function verifyAdminEmergencyContact(contactId: string, request: EmergencyVerificationRequest): Promise<AdminEmergencyContact> {
  return apiRequest<AdminEmergencyContact>(`/admin/emergency/contacts/${encodeURIComponent(contactId)}/verifications`, {
    method: "POST",
    body: JSON.stringify(request),
  });
}

export function changeAdminEmergencyContactStatus(contactId: string, request: EmergencyStatusChangeRequest): Promise<AdminEmergencyContact> {
  return apiRequest<AdminEmergencyContact>(`/admin/emergency/contacts/${encodeURIComponent(contactId)}/status`, {
    method: "PUT",
    body: JSON.stringify(request),
  });
}

export function getEmergencyServices(locale: "fr-MA" | "ar-MA"): Promise<EmergencyServiceView[]> {
  const params = new URLSearchParams({ locale });
  return apiRequest<EmergencyServiceView[]>(`/emergency/services?${params.toString()}`);
}
