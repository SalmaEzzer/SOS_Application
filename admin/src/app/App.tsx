import { BrowserRouter, Link, Navigate, Outlet, Route, Routes } from "react-router-dom";
import { AdminLayout } from "./AdminLayout";
import { useAuth } from "./AuthProvider";
import { LocaleProvider, useLocale } from "./LocaleProvider";
import { DashboardPage } from "../pages/DashboardPage";
import { LoginPage } from "../pages/LoginPage";
import { ModulePage, type AdminModule } from "../pages/ModulePage";
import { UsersPage } from "../pages/UsersPage";
import { RegionsPage } from "../pages/RegionsPage";
import { CitiesPage } from "../pages/CitiesPage";
import { EmergencySourcesPage } from "../pages/EmergencySourcesPage";
import { EmergencyContactsPage } from "../pages/EmergencyContactsPage";

function ProtectedRoutes() {
  const { status, identity } = useAuth();
  if (status !== "authenticated" || !identity?.roles.includes("ADMIN")) {
    return <Navigate to="/login" replace />;
  }
  return <Outlet />;
}

function NotFoundPage() {
  const { t } = useLocale();
  return <main className="not-found"><span className="not-found__code">404</span><h1>{t("pageMissing")}</h1><Link className="button button--primary" to="/dashboard">{t("backHome")}</Link></main>;
}

function ModuleRoute({ module, icon }: { module: AdminModule; icon: Parameters<typeof ModulePage>[0]["icon"] }) {
  return <ModulePage module={module} icon={icon} />;
}

function ApplicationRoutes() {
  return <BrowserRouter>
    <LocaleProvider>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route element={<ProtectedRoutes />}>
          <Route element={<AdminLayout />}>
            <Route index element={<Navigate to="/dashboard" replace />} />
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/resources" element={<ModuleRoute module="resources" icon="resources" />} />
            <Route path="/categories" element={<ModuleRoute module="categories" icon="categories" />} />
            <Route path="/cities" element={<CitiesPage />} />
            <Route path="/regions" element={<RegionsPage />} />
            <Route path="/users" element={<UsersPage />} />
            <Route path="/users/:userId" element={<UsersPage />} />
            <Route path="/proposals" element={<ModuleRoute module="proposals" icon="proposals" />} />
            <Route path="/reports" element={<ModuleRoute module="reports" icon="reports" />} />
            <Route path="/emergency" element={<EmergencySourcesPage />} />
            <Route path="/emergency/contacts" element={<EmergencyContactsPage />} />
            <Route path="/settings" element={<ModuleRoute module="settings" icon="settings" />} />
          </Route>
        </Route>
        <Route path="/" element={<Navigate to="/dashboard" replace />} />
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </LocaleProvider>
  </BrowserRouter>;
}

export function App() {
  return <ApplicationRoutes />;
}
