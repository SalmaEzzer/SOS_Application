import { useState } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { authActions, useAuth } from "./AuthProvider";
import { useLocale, type Locale } from "./LocaleProvider";
import { Icon, type IconName } from "../components/Icon";
import { Button } from "../components/ui";

const navigation: Array<{ path: string; key: "dashboard" | "resources" | "categories" | "cities" | "regions" | "users" | "proposals" | "reports" | "officialSources" | "emergencyContactsNav" | "settings"; icon: IconName }> = [
  { path: "/dashboard", key: "dashboard", icon: "dashboard" },
  { path: "/resources", key: "resources", icon: "resources" },
  { path: "/categories", key: "categories", icon: "categories" },
  { path: "/cities", key: "cities", icon: "cities" },
  { path: "/regions", key: "regions", icon: "cities" },
  { path: "/users", key: "users", icon: "users" },
  { path: "/proposals", key: "proposals", icon: "proposals" },
  { path: "/reports", key: "reports", icon: "reports" },
  { path: "/emergency", key: "officialSources", icon: "emergency" },
  { path: "/emergency/contacts", key: "emergencyContactsNav", icon: "emergency" },
  { path: "/settings", key: "settings", icon: "settings" },
];

export function AdminLayout() {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const { identity } = useAuth();
  const { t, locale, direction, setLocale } = useLocale();
  const location = useLocation();
  const navigate = useNavigate();
  const titleKey = navigation.find(({ path }) => path === location.pathname)?.key ?? "dashboard";

  const signOut = async () => {
    await authActions.logout();
    navigate("/login", { replace: true });
  };

  return <div className="app-shell" dir={direction}>
    {mobileMenuOpen ? <button className="mobile-scrim" aria-label={t("menu")} onClick={() => setMobileMenuOpen(false)} /> : null}
    <aside className={`sidebar ${mobileMenuOpen ? "sidebar--open" : ""}`} aria-label={t("menu")}>
      <div className="sidebar__brand"><span className="brand-mark"><Icon name="pulse" size={22} /></span><span className="brand-word">SOS</span><span className="brand-badge">ADMIN</span></div>
      <div className="sidebar__caption">{t("menu")}</div>
      <nav className="sidebar__nav">
        {navigation.map(({ path, key, icon }) => <NavLink
          to={path}
          key={path}
          end={path === "/dashboard"}
          onClick={() => setMobileMenuOpen(false)}
          className={({ isActive }) => `sidebar-link${isActive ? " sidebar-link--active" : ""}`}
        ><Icon name={icon} size={19} /><span>{t(key)}</span></NavLink>)}
      </nav>
      <div className="sidebar__footer"><div className="sidebar__safety"><span><Icon name="shield" size={17} /></span><div><strong>SOS</strong><small>Rabat · Salé · Kénitra</small></div></div></div>
    </aside>
    <div className="workspace">
      <header className="topbar">
        <div className="topbar__start">
          <button className="icon-button mobile-menu-button" type="button" aria-label={t("menu")} aria-expanded={mobileMenuOpen} onClick={() => setMobileMenuOpen(!mobileMenuOpen)}><Icon name="menu" /></button>
          <div className="breadcrumb"><span>{t("admin")}</span><span className="breadcrumb__divider">/</span><strong>{t(titleKey)}</strong></div>
        </div>
        <div className="topbar__actions">
          <label className="language-select"><Icon name="globe" size={17} /><span className="sr-only">{t("language")}</span><select value={locale} aria-label={t("language")} onChange={(event) => setLocale(event.currentTarget.value as Locale)}><option value="fr-MA">{t("french")}</option><option value="ar-MA">{t("arabic")}</option></select><Icon name="chevron" size={14} /></label>
          <div className="admin-identity"><span className="admin-avatar" aria-hidden="true">{identity?.email.slice(0, 1).toUpperCase() ?? "A"}</span><span className="admin-identity__text"><strong>{identity?.email ?? "ADMIN"}</strong><small>{t("admin")}</small></span></div>
          <Button variant="quiet" icon="logout" className="logout-button" onClick={signOut}><span>{t("logout")}</span></Button>
        </div>
      </header>
      <main className="workspace__main"><Outlet /></main>
      <footer className="workspace__footer"><span>SOS · {t("admin")}</span><span>v0.1 · Rabat-Salé-Kénitra</span></footer>
    </div>
  </div>;
}
