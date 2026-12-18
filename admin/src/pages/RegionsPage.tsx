import { useEffect, useState, type FormEvent } from "react";
import { useLocale } from "../app/LocaleProvider";
import { DataTable, type DataColumn } from "../components/DataTable";
import { Button, Card, EmptyState, ErrorState, LoadingState, StatusBadge, TextField } from "../components/ui";
import { ApiError } from "../services/httpClient";
import { createAdminRegion, getAdminRegions, updateAdminRegion } from "../services/adminRegions";
import type { AdminLocationView, AdminLocale, PageMetadata, RegionTranslation, RegionWrite } from "../types/api";

const PAGE_SIZE = 20;

export function RegionsPage() {
  const { t } = useLocale();
  const [regions, setRegions] = useState<AdminLocationView[]>([]);
  const [pageInfo, setPageInfo] = useState<PageMetadata | null>(null);
  const [page, setPage] = useState(0);
  const [retryCount, setRetryCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<"unavailable" | "general" | null>(null);
  const [formRegion, setFormRegion] = useState<AdminLocationView | null | undefined>(undefined);
  const [formError, setFormError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [actionError, setActionError] = useState(false);
  const [busyRegionId, setBusyRegionId] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    getAdminRegions({ page, size: PAGE_SIZE, sort: "name,asc" }).then((result) => {
      if (!active) return;
      setRegions(result.content);
      setPageInfo(result.page);
    }).catch((cause: unknown) => {
      if (!active) return;
      setError(cause instanceof ApiError && cause.status === 404 ? "unavailable" : "general");
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [page, retryCount]);

  const reload = () => {
    setLoading(true);
    setError(null);
    setActionError(false);
    setRetryCount((count) => count + 1);
  };

  const saveRegion = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (saving || formRegion === undefined) return;
    const form = new FormData(event.currentTarget);
    const translations: RegionTranslation[] = (["fr-MA", "ar-MA"] as const)
      .map((locale) => ({ locale, name: String(form.get(locale) ?? "").trim() }))
      .filter((translation) => translation.name.length > 0);
    if (translations.length === 0) {
      setFormError(true);
      return;
    }
    const code = String(form.get("code") ?? "").trim();
    const body: RegionWrite = {
      ...(code ? { code } : {}),
      isActive: form.get("isActive") === "on",
      translations,
    };
    setSaving(true);
    setFormError(false);
    setActionError(false);
    try {
      if (formRegion) await updateAdminRegion(formRegion.id, body);
      else await createAdminRegion(body);
      setFormRegion(undefined);
      reload();
    } catch {
      setActionError(true);
    } finally {
      setSaving(false);
    }
  };

  const toggleRegion = async (region: AdminLocationView) => {
    setBusyRegionId(region.id);
    setActionError(false);
    try {
      await updateAdminRegion(region.id, { isActive: !region.isActive });
      reload();
    } catch {
      setActionError(true);
    } finally {
      setBusyRegionId(null);
    }
  };

  const columns: Array<DataColumn<AdminLocationView>> = [
    { key: "code", header: t("regionsCode"), render: (region) => <span dir="ltr">{region.code}</span> },
    { key: "fr-MA", header: t("regionsFrenchName"), render: (region) => translationName(region, "fr-MA") },
    { key: "ar-MA", header: t("regionsArabicName"), render: (region) => <span lang="ar" dir="rtl">{translationName(region, "ar-MA")}</span> },
    { key: "active", header: t("regionsStatus"), render: (region) => <StatusBadge tone={region.isActive ? "success" : "neutral"}>{t(region.isActive ? "regionsActive" : "regionsInactive")}</StatusBadge> },
    { key: "actions", header: t("regionsActions"), render: (region) => <div className="regions-row-actions">
      <Button variant="secondary" onClick={() => { setFormRegion(region); setFormError(false); setActionError(false); }}>{t("regionsEdit")}</Button>
      <Button variant="quiet" busy={busyRegionId === region.id} disabled={busyRegionId !== null} onClick={() => void toggleRegion(region)}>{t(region.isActive ? "regionsDeactivate" : "regionsActivate")}</Button>
    </div> },
  ];

  return <div className="page-stack regions-page">
    <div className="users-heading"><div><span className="eyebrow">SOS</span><h1>{t("regionsTitle")}</h1><p>{t("regionsDescription")}</p></div>
      <Button onClick={() => { setFormRegion(null); setFormError(false); setActionError(false); }}>{t("regionsCreate")}</Button>
    </div>
    {actionError ? <Card><ErrorState title={t("regionsSaveErrorTitle")} description={t("regionsSaveError")} /></Card> : null}
    {formRegion !== undefined ? <Card className="regions-form-card">
      <h2>{t(formRegion ? "regionsEditTitle" : "regionsCreateTitle")}</h2>
      {formError ? <p className="field__error" role="alert">{t("regionsTranslationRequired")}</p> : null}
      <form className="regions-form" onSubmit={(event) => void saveRegion(event)}>
        <TextField label={t("regionsCode")} name="code" maxLength={32} defaultValue={formRegion?.code ?? ""} />
        <TextField label={t("regionsFrenchName")} name="fr-MA" maxLength={160} defaultValue={formRegion ? translationName(formRegion, "fr-MA") : ""} />
        <TextField label={t("regionsArabicName")} name="ar-MA" maxLength={160} dir="rtl" lang="ar" defaultValue={formRegion ? translationName(formRegion, "ar-MA") : ""} />
        <label className="regions-active-field"><input type="checkbox" name="isActive" defaultChecked={formRegion?.isActive ?? true} />{t("regionsActive")}</label>
        <div className="regions-form-actions"><Button type="submit" busy={saving}>{t("regionsSave")}</Button><Button type="button" variant="secondary" disabled={saving} onClick={() => setFormRegion(undefined)}>{t("regionsCancel")}</Button></div>
      </form>
    </Card> : null}
    <Card className="regions-panel">
      {loading ? <LoadingState label={t("loading")} /> : error ? <ErrorState
        title={t(error === "unavailable" ? "regionsUnavailableTitle" : "regionsErrorTitle")}
        description={t(error === "unavailable" ? "regionsUnavailable" : "regionsError")}
        action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>}
      /> : regions.length === 0 ? <EmptyState title={t("regionsEmptyTitle")} description={t("regionsEmpty")} icon="cities" /> : <>
        <DataTable columns={columns} rows={regions} getRowKey={(region) => region.id} emptyMessage={t("regionsEmpty")} />
        {pageInfo ? <div className="users-pagination">
          <span>{t("regionsTotal").replace("{count}", String(pageInfo.totalElements))}</span>
          <div><Button variant="secondary" disabled={pageInfo.page <= 0} onClick={() => { setLoading(true); setError(null); setPage((current) => Math.max(0, current - 1)); }}>{t("usersPrevious")}</Button>
            <span>{t("usersPage").replace("{current}", String(pageInfo.page + 1)).replace("{total}", String(Math.max(pageInfo.totalPages, 1)))}</span>
            <Button variant="secondary" disabled={!pageInfo.hasNext} onClick={() => { setLoading(true); setError(null); setPage((current) => current + 1); }}>{t("usersNext")}</Button></div>
        </div> : null}
      </>}
    </Card>
  </div>;
}

function translationName(region: AdminLocationView, locale: AdminLocale): string {
  return region.translations.find((translation) => translation.locale === locale)?.name ?? "—";
}
