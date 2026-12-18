import type { AdminLocationView, PageResponse, RegionWrite } from "../types/api";
import { apiRequest } from "./httpClient";

export interface AdminRegionFilters {
  page: number;
  size: number;
  sort: "name,asc";
}

export function getAdminRegions(filters: AdminRegionFilters): Promise<PageResponse<AdminLocationView>> {
  const params = new URLSearchParams({
    page: String(filters.page),
    size: String(filters.size),
    sort: filters.sort,
  });
  return apiRequest<PageResponse<AdminLocationView>>(`/admin/locations/regions?${params.toString()}`);
}

export function createAdminRegion(region: RegionWrite): Promise<AdminLocationView> {
  return apiRequest<AdminLocationView>("/admin/locations/regions", {
    method: "POST",
    body: JSON.stringify(region),
  });
}

export function updateAdminRegion(regionId: string, region: RegionWrite): Promise<AdminLocationView> {
  return apiRequest<AdminLocationView>(`/admin/locations/regions/${encodeURIComponent(regionId)}`, {
    method: "PATCH",
    body: JSON.stringify(region),
  });
}
