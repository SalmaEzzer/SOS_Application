import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { useAuth } from "../app/AuthProvider";
import { useLocale } from "../app/LocaleProvider";
import { Icon, type IconName } from "../components/Icon";
import { Button, Card, EmptyState, ErrorState, LoadingState, StatusBadge } from "../components/ui";
import { getAdminStats } from "../services/adminStats";
import { ApiError } from "../services/httpClient";
import type { AdminStats } from "../types/api";

const modules: Array<{ path: string; key: "resources" | "categories" | "cities" | "users" | "proposals" | "reports" | "emergency" | "settings"; icon: IconName; tint: string }> = [
  { path: "/resources", key: "resources", icon: "resources", tint: "blue" },
  { path: "/categories", key: "categories", icon: "categories", tint: "purple" },
  { path: "/cities", key: "cities", icon: "cities", tint: "amber" },
  { path: "/users", key: "users", icon: "users", tint: "green" },
  { path: "/proposals", key: "proposals", icon: "proposals", tint: "blue" },
  { path: "/reports", key: "reports", icon: "reports", tint: "red" },
  { path: "/emergency", key: "emergency", icon: "emergency", tint: "red" },
  { path: "/settings", key: "settings", icon: "settings", tint: "gray" },
];

export function DashboardPage() {
  const { identity } = useAuth();
  const { t, locale } = useLocale();
  const [loaded, setLoaded] = useState<{ attempt: number; kind: "success" | "error" | "unavailable"; stats?: AdminStats }>({ attempt: -1, kind: "error" });
  const [retryCount, setRetryCount] = useState(0);

  useEffect(() => {
    let active = true;
    getAdminStats().then((result) => {
      if (active) setLoaded({ attempt: retryCount, kind: "success", stats: result });
    }).catch((error: unknown) => {
      if (active) {
        const kind = error instanceof ApiError && error.status === 404 ? "unavailable" : "error";
        setLoaded({ attempt: retryCount, kind });
      }
    });
    return () => { active = false; };
  }, [retryCount]);

  const loading = loaded.attempt !== retryCount;
  const stats = loaded.kind === "success" ? loaded.stats : null;
  const numberFormat = new Intl.NumberFormat(locale);
  const metrics: Array<{ key: string; label: string; value: number }> = [];
  if (stats?.resourcesByStatus) {
    Object.entries(stats.resourcesByStatus).forEach(([status, value]) => {
      if (Number.isFinite(value)) metrics.push({ key: `resources-${status}`, label: `${t("statsResourcesByStatus")} · ${status}`, value });
    });
  }
  if (typeof stats?.pendingProposals === "number") metrics.push({ key: "pending-proposals", label: t("statsPendingProposals"), value: stats.pendingProposals });
  if (typeof stats?.openReports === "number") metrics.push({ key: "open-reports", label: t("statsOpenReports"), value: stats.openReports });
  if (typeof stats?.emergencyContactsToVerify === "number") metrics.push({ key: "contacts-to-verify", label: t("statsEmergencyContactsToVerify"), value: stats.emergencyContactsToVerify });

  return <div className="page-stack">
    <Card className="welcome-card">
      <div className="welcome-card__copy">
        <span className="eyebrow">{t("admin")}</span>
        <h2>{t("welcome")}</h2>
        <p>{t("welcomeText")}</p>
        <StatusBadge tone="success">{t("backendVerified")}</StatusBadge>
      </div>
      <div className="welcome-card__visual" aria-hidden="true"><span className="welcome-card__circle"><Icon name="pulse" size={44} /></span><span className="welcome-card__halo" /></div>
    </Card>
    <section className="dashboard-stats" aria-labelledby="dashboard-stats-title">
      <div className="section-heading"><div><span className="eyebrow">SOS</span><h2 id="dashboard-stats-title">{t("statsTitle")}</h2></div></div>
      {loading ? <LoadingState label={t("loading")} /> : loaded.kind === "unavailable" ? (
        <ErrorState title={t("statsUnavailableTitle")} description={t("statsUnavailable")} action={<Button variant="secondary" onClick={() => setRetryCount((count) => count + 1)}>{t("retry")}</Button>} />
      ) : stats === null ? (
        <ErrorState title={t("statsErrorTitle")} description={t("statsError")} action={<Button variant="secondary" onClick={() => setRetryCount((count) => count + 1)}>{t("retry")}</Button>} />
      ) : metrics.length === 0 ? (
        <Card><EmptyState title={t("statsEmptyTitle")} description={t("statsEmpty")} icon="pulse" /></Card>
      ) : (
        <div className="dashboard-stats-grid">
          {metrics.map(({ key, label, value }) => <Card className="dashboard-stat" key={key}>
            <span>{label}</span><strong>{numberFormat.format(value)}</strong>
          </Card>)}
        </div>
      )}
    </section>
    <div className="section-heading"><div><span className="eyebrow">SOS</span><h2>{t("modules")}</h2></div></div>
    <div className="module-grid">
      {modules.map(({ path, key, icon, tint }) => <Link className="module-card" to={path} key={key}>
        <span className={`module-card__icon module-card__icon--${tint}`}><Icon name={icon} size={21} /></span>
        <span className="module-card__content"><strong>{t(key)}</strong><small>{t("moduleReady")}</small></span>
        <Icon className="module-card__arrow" name="arrow" size={17} />
      </Link>)}
    </div>
    <p className="dashboard-note"><Icon name="shield" size={16} />{identity?.email}</p>
  </div>;
}
