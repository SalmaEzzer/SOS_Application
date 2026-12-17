import { Link } from "react-router-dom";
import { useAuth } from "../app/AuthProvider";
import { useLocale } from "../app/LocaleProvider";
import { Icon, type IconName } from "../components/Icon";
import { Card, StatusBadge } from "../components/ui";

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
  const { t } = useLocale();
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
