import type { AdminStats } from "../types/api";
import { apiRequest } from "./httpClient";

export function getAdminStats(): Promise<AdminStats> {
  return apiRequest<AdminStats>("/admin/stats");
}
