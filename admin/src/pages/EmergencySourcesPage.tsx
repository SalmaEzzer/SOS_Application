import { useEffect, useState, type FormEvent } from "react";
import { useLocale } from "../app/LocaleProvider";
import { DataTable, type DataColumn } from "../components/DataTable";
import { Button, Card, EmptyState, ErrorState, LoadingState, StatusBadge, TextField } from "../components/ui";
import { ApiError } from "../services/httpClient";
import {
  createAdminEmergencySource,
  getAdminEmergencySources,
  type EmergencySourceSort,
  updateAdminEmergencySource,
} from "../services/adminEmergencySources";
import type { OfficialEmergencySource, OfficialSourceWrite, PageMetadata } from "../types/api";

const PAGE_SIZE = 20;

export function EmergencySourcesPage() {
  const { t, locale } = useLocale();
  const [sources, setSources] = useState<OfficialEmergencySource[]>([]);
  const [pageInfo, setPageInfo] = useState<PageMetadata | null>(null);
  const [page, setPage] = useState(0);
  const [activeFilter, setActiveFilter] = useState<"" | "true" | "false">("");
  const [sort, setSort] = useState<EmergencySourceSort>("sourceName,asc");
  const [retryCount, setRetryCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<"unavailable" | "general" | null>(null);
  const [formSource, setFormSource] = useState<OfficialEmergencySource | null | undefined>(undefined);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState(false);
  const [actionError, setActionError] = useState(false);
  const [busySourceId, setBusySourceId] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    getAdminEmergencySources({
      page,
      size: PAGE_SIZE,
      sort,
      ...(activeFilter ? { active: activeFilter === "true" } : {}),
    }).then((result) => {
      if (!active) return;
      setSources(result.content);
      setPageInfo(result.page);
    }).catch((cause: unknown) => {
      if (!active) return;
      setError(cause instanceof ApiError && cause.status === 404 ? "unavailable" : "general");
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [page, activeFilter, sort, retryCount]);

  const reload = () => {
    setLoading(true);
    setError(null);
    setActionError(false);
    setRetryCount((count) => count + 1);
  };

  const saveSource = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (saving || formSource === undefined) return;
    const form = new FormData(event.currentTarget);
    const sourceName = String(form.get("sourceName") ?? "").trim();
    const authority = String(form.get("authority") ?? "").trim();
    if (!sourceName || !authority) {
      setFormError(true);
      return;
    }
    const write: OfficialSourceWrite = {
      sourceName,
      authority,
      sourceUrl: String(form.get("sourceUrl") ?? "").trim() || null,
      officialReference: String(form.get("officialReference") ?? "").trim() || null,
      isActive: form.get("isActive") === "on",
    };
    setSaving(true);
    setFormError(false);
    setActionError(false);
    try {
      if (formSource) await updateAdminEmergencySource(formSource.id, write);
      else await createAdminEmergencySource(write);
      setFormSource(undefined);
      reload();
    } catch {
      setActionError(true);
    } finally {
      setSaving(false);
    }
  };

  const changeSourceStatus = async (source: OfficialEmergencySource) => {
    setBusySourceId(source.id);
    setActionError(false);
    try {
      await updateAdminEmergencySource(source.id, {
        sourceName: source.sourceName,
        authority: source.authority,
        sourceUrl: source.sourceUrl,
        officialReference: source.officialReference,
        isActive: !source.isActive,
      });
      reload();
    } catch {
      setActionError(true);
    } finally {
      setBusySourceId(null);
    }
  };

  const columns: Array<DataColumn<OfficialEmergencySource>> = [
    { key: "sourceName", header: t("sourcesName"), render: (source) => source.sourceName },
    { key: "authority", header: t("sourcesAuthority"), render: (source) => source.authority },
    { key: "sourceUrl", header: t("sourcesUrl"), render: (source) => source.sourceUrl ? <a href={source.sourceUrl} target="_blank" rel="noreferrer" dir="ltr">{source.sourceUrl}</a> : t("sourcesNotProvided") },
    { key: "officialReference", header: t("sourcesReference"), render: (source) => <span dir="auto">{source.officialReference || t("sourcesNotProvided")}</span> },
    { key: "active", header: t("sourcesStatus"), render: (source) => <StatusBadge tone={source.isActive ? "success" : "neutral"}>{t(source.isActive ? "sourcesActive" : "sourcesInactive")}</StatusBadge> },
    { key: "createdAt", header: t("sourcesCreatedAt"), render: (source) => new Intl.DateTimeFormat(locale, { dateStyle: "medium" }).format(new Date(source.createdAt)) },
    { key: "actions", header: t("sourcesActions"), render: (source) => <div className="regions-row-actions">
      <Button variant="secondary" onClick={() => { setFormSource(source); setFormError(false); setActionError(false); }}>{t("sourcesEdit")}</Button>
      <Button variant="quiet" busy={busySourceId === source.id} disabled={busySourceId !== null} onClick={() => void changeSourceStatus(source)}>{t(source.isActive ? "sourcesDeactivate" : "sourcesActivate")}</Button>
    </div> },
  ];

  return <div className="page-stack regions-page sources-page">
    <div className="users-heading"><div><span className="eyebrow">SOS</span><h1>{t("sourcesTitle")}</h1><p>{t("sourcesDescription")}</p></div>
      <Button onClick={() => { setFormSource(null); setFormError(false); setActionError(false); }}>{t("sourcesCreate")}</Button>
    </div>
    {actionError ? <Card><ErrorState title={t("sourcesSaveErrorTitle")} description={t("sourcesSaveError")} /></Card> : null}
    {formSource !== undefined ? <Card className="regions-form-card">
      <h2>{t(formSource ? "sourcesEditTitle" : "sourcesCreateTitle")}</h2>
      {formError ? <p className="field__error" role="alert">{t("sourcesRequired")}</p> : null}
      <form className="sources-form" onSubmit={(event) => void saveSource(event)}>
        <TextField label={t("sourcesName")} name="sourceName" maxLength={200} required defaultValue={formSource?.sourceName ?? ""} />
        <TextField label={t("sourcesAuthority")} name="authority" maxLength={200} required defaultValue={formSource?.authority ?? ""} />
        <TextField label={t("sourcesUrl")} name="sourceUrl" type="url" defaultValue={formSource?.sourceUrl ?? ""} dir="ltr" />
        <TextField label={t("sourcesReference")} name="officialReference" defaultValue={formSource?.officialReference ?? ""} />
        <label className="regions-active-field"><input type="checkbox" name="isActive" defaultChecked={formSource?.isActive ?? true} />{t("sourcesActive")}</label>
        <div className="regions-form-actions"><Button type="submit" busy={saving}>{t("regionsSave")}</Button><Button type="button" variant="secondary" disabled={saving} onClick={() => setFormSource(undefined)}>{t("regionsCancel")}</Button></div>
      </form>
    </Card> : null}
    <Card className="regions-panel">
      <div className="sources-filters">
        <label className="field"><span>{t("sourcesStatusFilter")}</span><select value={activeFilter} onChange={(event) => { setLoading(true); setError(null); setPage(0); setActiveFilter(event.currentTarget.value as "" | "true" | "false"); }}>
          <option value="">{t("sourcesAllStatuses")}</option><option value="true">{t("sourcesActive")}</option><option value="false">{t("sourcesInactive")}</option>
        </select></label>
        <label className="field"><span>{t("sourcesSort")}</span><select value={sort} onChange={(event) => { setLoading(true); setError(null); setPage(0); setSort(event.currentTarget.value as EmergencySourceSort); }}>
          <option value="sourceName,asc">{t("sourcesSortNameAsc")}</option><option value="sourceName,desc">{t("sourcesSortNameDesc")}</option><option value="authority,asc">{t("sourcesSortAuthorityAsc")}</option><option value="authority,desc">{t("sourcesSortAuthorityDesc")}</option>
        </select></label>
      </div>
      {loading ? <LoadingState label={t("loading")} /> : error ? <ErrorState
        title={t(error === "unavailable" ? "sourcesUnavailableTitle" : "sourcesErrorTitle")}
        description={t(error === "unavailable" ? "sourcesUnavailable" : "sourcesError")}
        action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>}
      /> : sources.length === 0 ? <EmptyState title={t("sourcesEmptyTitle")} description={t("sourcesEmpty")} icon="emergency" /> : <>
        <DataTable columns={columns} rows={sources} getRowKey={(source) => source.id} emptyMessage={t("sourcesEmpty")} />
        {pageInfo ? <div className="users-pagination">
          <span>{t("sourcesTotal").replace("{count}", String(pageInfo.totalElements))}</span>
          <div><Button variant="secondary" disabled={pageInfo.page <= 0} onClick={() => { setLoading(true); setError(null); setPage((current) => Math.max(0, current - 1)); }}>{t("usersPrevious")}</Button>
            <span>{t("usersPage").replace("{current}", String(pageInfo.page + 1)).replace("{total}", String(Math.max(pageInfo.totalPages, 1)))}</span>
            <Button variant="secondary" disabled={!pageInfo.hasNext} onClick={() => { setLoading(true); setError(null); setPage((current) => current + 1); }}>{t("usersNext")}</Button></div>
        </div> : null}
      </>}
    </Card>
  </div>;
}
