import { QueuePage } from "./QueuePage";
import { useLocale } from "../app/LocaleProvider";
import { Icon, type IconName } from "../components/Icon";
import { Card, EmptyState, StatusBadge } from "../components/ui";

export type AdminModule = "resources" | "categories" | "cities" | "users" | "proposals" | "reports" | "emergency" | "settings";

export function ModulePage({ module, icon }: { module: AdminModule; icon: IconName }) {
  const { t } = useLocale();
  if (module === "resources" || module === "categories" || module === "proposals" || module === "reports") {
    return <QueuePage key={module} module={module} />;
  }
  const isSettings = module === "settings";
  return <div className="page-stack">
    <Card className="module-intro">
      <span className="module-card__icon module-card__icon--blue"><Icon name={icon} size={22} /></span>
      <div><StatusBadge tone="info">{t("moduleTitle")}</StatusBadge><p>{isSettings ? t("settingsText") : t("moduleText")}</p></div>
    </Card>
    <Card className="empty-panel">
      <EmptyState title={t("noData")} description={t("noDataHelp")} icon={icon} />
    </Card>
  </div>;
}
