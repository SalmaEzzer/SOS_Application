import type { OfficialEmergencySource, OfficialSourceWrite, PageResponse } from "../types/api";
import { apiRequest } from "./httpClient";

export type EmergencySourceSort = "sourceName,asc" | "sourceName,desc" | "authority,asc" | "authority,desc";

export interface AdminEmergencySourceFilters {
  page: number;
  size: number;
  sort: EmergencySourceSort;
  active?: boolean;
}

export function getAdminEmergencySources(filters: AdminEmergencySourceFilters): Promise<PageResponse<OfficialEmergencySource>> {
  const params = new URLSearchParams({
    page: String(filters.page),
    size: String(filters.size),
    sort: filters.sort,
  });
  if (filters.active !== undefined) params.set("active", String(filters.active));
  return apiRequest<PageResponse<OfficialEmergencySource>>(`/admin/emergency/sources?${params.toString()}`);
}

export function createAdminEmergencySource(source: OfficialSourceWrite): Promise<OfficialEmergencySource> {
  return apiRequest<OfficialEmergencySource>("/admin/emergency/sources", {
    method: "POST",
    body: JSON.stringify(source),
  });
}

export function updateAdminEmergencySource(sourceId: string, source: OfficialSourceWrite): Promise<OfficialEmergencySource> {
  return apiRequest<OfficialEmergencySource>(`/admin/emergency/sources/${encodeURIComponent(sourceId)}`, {
    method: "PATCH",
    body: JSON.stringify(source),
  });
}
