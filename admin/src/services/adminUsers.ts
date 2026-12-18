import type { AdminUser, AdminUserDetail, PageResponse, UserStatus } from "../types/api";
import { apiRequest } from "./httpClient";

export interface AdminUserFilters {
  page: number;
  size: number;
  sort: "createdAt,desc";
  status?: UserStatus;
  q?: string;
}

export function getAdminUsers(filters: AdminUserFilters): Promise<PageResponse<AdminUser>> {
  const params = new URLSearchParams({
    page: String(filters.page),
    size: String(filters.size),
    sort: filters.sort,
  });
  if (filters.status) params.set("status", filters.status);
  if (filters.q) params.set("q", filters.q);
  return apiRequest<PageResponse<AdminUser>>(`/admin/users?${params.toString()}`);
}

export function getAdminUser(userId: string): Promise<AdminUserDetail> {
  return apiRequest<AdminUserDetail>(`/admin/users/${encodeURIComponent(userId)}`);
}
