import type { AdminCityView, CityWrite, PageResponse } from "../types/api";
import { apiRequest } from "./httpClient";

export type CitySort = "name,asc" | "name,desc" | "code,asc" | "code,desc";

export interface AdminCityFilters {
  page: number;
  size: number;
  sort: CitySort;
  regionId?: string;
  active?: boolean;
}

export function getAdminCities(filters: AdminCityFilters): Promise<PageResponse<AdminCityView>> {
  const params = new URLSearchParams({
    page: String(filters.page),
    size: String(filters.size),
    sort: filters.sort,
  });
  if (filters.regionId) params.set("regionId", filters.regionId);
  if (filters.active !== undefined) params.set("active", String(filters.active));
  return apiRequest<PageResponse<AdminCityView>>(`/admin/locations/cities?${params.toString()}`);
}

export function createAdminCity(city: CityWrite): Promise<AdminCityView> {
  return apiRequest<AdminCityView>("/admin/locations/cities", {
    method: "POST",
    body: JSON.stringify(city),
  });
}

export function updateAdminCity(cityId: string, city: CityWrite): Promise<AdminCityView> {
  return apiRequest<AdminCityView>(`/admin/locations/cities/${encodeURIComponent(cityId)}`, {
    method: "PATCH",
    body: JSON.stringify(city),
  });
}
