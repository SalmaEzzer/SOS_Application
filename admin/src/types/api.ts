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
