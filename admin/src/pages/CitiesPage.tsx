import { useEffect, useState, type FormEvent } from "react";
import { useLocale } from "../app/LocaleProvider";
import { DataTable, type DataColumn } from "../components/DataTable";
import { Button, Card, EmptyState, ErrorState, LoadingState, StatusBadge, TextField } from "../components/ui";
import { ApiError } from "../services/httpClient";
import { createAdminCity, getAdminCities, type CitySort, updateAdminCity } from "../services/adminCities";
import { getAdminRegions } from "../services/adminRegions";
import type { AdminCityView, AdminLocationView, AdminLocale, CityWrite, PageMetadata, RegionTranslation } from "../types/api";

const PAGE_SIZE = 20;
const REGION_PAGE_SIZE = 50;

type CityFormMode = "create" | "edit" | "status";

export function CitiesPage() {
  const { t, locale } = useLocale();
  const [cities, setCities] = useState<AdminCityView[]>([]);
  const [regions, setRegions] = useState<AdminLocationView[]>([]);
  const [pageInfo, setPageInfo] = useState<PageMetadata | null>(null);
  const [page, setPage] = useState(0);
  const [regionFilter, setRegionFilter] = useState("");
  const [activeFilter, setActiveFilter] = useState<"" | "true" | "false">("");
  const [sort, setSort] = useState<CitySort>("name,asc");
  const [retryCount, setRetryCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<"unavailable" | "general" | null>(null);
  const [regionsLoading, setRegionsLoading] = useState(true);
  const [regionsError, setRegionsError] = useState(false);
  const [formMode, setFormMode] = useState<CityFormMode | null>(null);
  const [formCity, setFormCity] = useState<AdminCityView | null>(null);
  const [formRegionId, setFormRegionId] = useState("");
  const [formError, setFormError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [actionError, setActionError] = useState(false);
  const [busyCityId, setBusyCityId] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    getAdminCities({
      page,
      size: PAGE_SIZE,
      sort,
      ...(regionFilter ? { regionId: regionFilter } : {}),
      ...(activeFilter ? { active: activeFilter === "true" } : {}),
    }).then((result) => {
      if (!active) return;
      setCities(result.content);
      setPageInfo(result.page);
    }).catch((cause: unknown) => {
      if (!active) return;
      setError(cause instanceof ApiError && cause.status === 404 ? "unavailable" : "general");
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [page, regionFilter, activeFilter, sort, retryCount]);

  useEffect(() => {
    let active = true;
    setRegionsLoading(true);
    setRegionsError(false);
    const loadRegions = async () => {
      const firstPage = await getAdminRegions({ page: 0, size: REGION_PAGE_SIZE, sort: "name,asc" });
      const remainingPages = await Promise.all(Array.from({ length: Math.max(0, firstPage.page.totalPages - 1) }, (_, index) =>
        getAdminRegions({ page: index + 1, size: REGION_PAGE_SIZE, sort: "name,asc" }),
      ));
      return [...firstPage.content, ...remainingPages.flatMap((result) => result.content)];
    };
    loadRegions().then((result) => {
      if (active) setRegions(result);
    }).catch(() => {
      if (active) setRegionsError(true);
    }).finally(() => {
      if (active) setRegionsLoading(false);
    });
    return () => { active = false; };
  }, [retryCount]);

  const reload = () => {
    setLoading(true);
    setError(null);
    setActionError(false);
    setRetryCount((count) => count + 1);
  };

  const startCreate = () => {
    setFormMode("create");
    setFormCity(null);
    setFormRegionId(regionFilter);
    setFormError(false);
    setActionError(false);
  };

  const startEdit = (city: AdminCityView) => {
    setFormMode("edit");
    setFormCity(city);
    setFormRegionId(city.regionId ?? regionFilter);
    setFormError(false);
    setActionError(false);
  };

  const startStatusChange = (city: AdminCityView) => {
    setFormMode("status");
    setFormCity(city);
    setFormRegionId(city.regionId ?? regionFilter);
    setFormError(false);
    setActionError(false);
  };

  const saveCity = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!formMode || saving) return;
    const form = new FormData(event.currentTarget);
    const selectedRegionId = String(form.get("regionId") ?? "");
    const translations: RegionTranslation[] = (["fr-MA", "ar-MA"] as const)
      .map((locale) => ({ locale, name: String(form.get(locale) ?? "").trim() }))
      .filter((translation) => translation.name.length > 0);
    if (!selectedRegionId || (formMode !== "status" && translations.length === 0)) {
      setFormError(true);
      return;
    }
    const cityWrite: CityWrite = {
      regionId: selectedRegionId,
      isActive: formMode === "status" ? !formCity?.isActive : form.get("isActive") === "on",
      ...(formMode === "status" ? {} : {
        ...(String(form.get("code") ?? "").trim() ? { code: String(form.get("code")).trim() } : {}),
        translations,
      }),
    };
    setSaving(true);
    setFormError(false);
    setActionError(false);
    try {
      if (formMode === "create") await createAdminCity(cityWrite);
      else if (formCity) await updateAdminCity(formCity.id, cityWrite);
      setFormMode(null);
      reload();
    } catch {
      setActionError(true);
    } finally {
      setSaving(false);
    }
  };

  const changeCityStatus = async (city: AdminCityView) => {
    const regionId = city.regionId ?? regionFilter;
    if (!regionId) {
      startStatusChange(city);
      return;
    }
    setBusyCityId(city.id);
    setActionError(false);
    try {
      await updateAdminCity(city.id, { regionId, isActive: !city.isActive });
      reload();
    } catch {
      setActionError(true);
    } finally {
      setBusyCityId(null);
    }
  };

  const selectedRegionName = regions.find((region) => region.id === regionFilter);
  const columns: Array<DataColumn<AdminCityView>> = [
    { key: "code", header: t("citiesCode"), render: (city) => <span dir="ltr">{city.code}</span> },
    { key: "fr-MA", header: t("citiesFrenchName"), render: (city) => translationName(city, "fr-MA") },
    { key: "ar-MA", header: t("citiesArabicName"), render: (city) => <span lang="ar" dir="rtl">{translationName(city, "ar-MA")}</span> },
    { key: "region", header: t("citiesRegion"), render: (city) => {
      const region = regions.find((item) => item.id === city.regionId) ?? selectedRegionName;
      return region ? translationName(region, locale) : t("citiesRegionNotProvided");
    } },
    { key: "active", header: t("citiesStatus"), render: (city) => <StatusBadge tone={city.isActive ? "success" : "neutral"}>{t(city.isActive ? "citiesActive" : "citiesInactive")}</StatusBadge> },
    { key: "actions", header: t("citiesActions"), render: (city) => <div className="regions-row-actions">
      <Button variant="secondary" disabled={regionsLoading || regionsError} onClick={() => startEdit(city)}>{t("citiesEdit")}</Button>
      <Button variant="quiet" busy={busyCityId === city.id} disabled={busyCityId !== null || regionsLoading || regionsError} onClick={() => void changeCityStatus(city)}>{t(city.isActive ? "citiesDeactivate" : "citiesActivate")}</Button>
    </div> },
  ];

  return <div className="page-stack regions-page cities-page">
    <div className="users-heading"><div><span className="eyebrow">SOS</span><h1>{t("citiesTitle")}</h1><p>{t("citiesDescription")}</p></div>
      <Button disabled={regionsLoading || regionsError} onClick={startCreate}>{t("citiesCreate")}</Button>
    </div>
    {regionsError ? <Card><ErrorState title={t("citiesRegionsUnavailableTitle")} description={t("citiesRegionsUnavailable")} action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>} /></Card> : null}
    {actionError ? <Card><ErrorState title={t("citiesSaveErrorTitle")} description={t("citiesSaveError")} /></Card> : null}
    {formMode ? <Card className="regions-form-card">
      <h2>{t(formMode === "create" ? "citiesCreateTitle" : formMode === "edit" ? "citiesEditTitle" : "citiesStatusTitle")}</h2>
      {formError ? <p className="field__error" role="alert">{t("citiesFormRequired")}</p> : null}
      <form className="cities-form" onSubmit={(event) => void saveCity(event)}>
        <label className="field"><span>{t("citiesRegion")}</span><select name="regionId" value={formRegionId} onChange={(event) => setFormRegionId(event.currentTarget.value)}>
          <option value="">{t("citiesChooseRegion")}</option>
          {regions.map((region) => <option key={region.id} value={region.id}>{translationName(region, "fr-MA")} · {translationName(region, "ar-MA")}</option>)}
        </select></label>
        {formMode !== "status" ? <>
          <TextField label={t("citiesCode")} name="code" maxLength={64} defaultValue={formCity?.code ?? ""} />
          <TextField label={t("citiesFrenchName")} name="fr-MA" maxLength={160} defaultValue={formCity ? translationName(formCity, "fr-MA") : ""} />
          <TextField label={t("citiesArabicName")} name="ar-MA" maxLength={160} dir="rtl" lang="ar" defaultValue={formCity ? translationName(formCity, "ar-MA") : ""} />
          <label className="regions-active-field"><input type="checkbox" name="isActive" defaultChecked={formCity?.isActive ?? true} />{t("citiesActive")}</label>
        </> : <p>{t(formCity?.isActive ? "citiesWillDeactivate" : "citiesWillActivate")}</p>}
        <div className="regions-form-actions"><Button type="submit" busy={saving}>{t(formMode === "status" ? "citiesConfirmStatus" : "regionsSave")}</Button><Button type="button" variant="secondary" disabled={saving} onClick={() => setFormMode(null)}>{t("regionsCancel")}</Button></div>
      </form>
    </Card> : null}
    <Card className="regions-panel">
      <div className="cities-filters">
        <label className="field"><span>{t("citiesRegionFilter")}</span><select value={regionFilter} disabled={regionsLoading || regionsError} onChange={(event) => { setLoading(true); setError(null); setPage(0); setRegionFilter(event.currentTarget.value); }}>
          <option value="">{t("citiesAllRegions")}</option>
          {regions.map((region) => <option key={region.id} value={region.id}>{translationName(region, "fr-MA")} · {translationName(region, "ar-MA")}</option>)}
        </select></label>
        <label className="field"><span>{t("citiesStatusFilter")}</span><select value={activeFilter} onChange={(event) => { setLoading(true); setError(null); setPage(0); setActiveFilter(event.currentTarget.value as "" | "true" | "false"); }}>
          <option value="">{t("citiesAllStatuses")}</option><option value="true">{t("citiesActive")}</option><option value="false">{t("citiesInactive")}</option>
        </select></label>
        <label className="field"><span>{t("citiesSort")}</span><select value={sort} onChange={(event) => { setLoading(true); setError(null); setPage(0); setSort(event.currentTarget.value as CitySort); }}>
          <option value="name,asc">{t("citiesSortNameAsc")}</option><option value="name,desc">{t("citiesSortNameDesc")}</option><option value="code,asc">{t("citiesSortCodeAsc")}</option><option value="code,desc">{t("citiesSortCodeDesc")}</option>
        </select></label>
      </div>
      {loading ? <LoadingState label={t("loading")} /> : error ? <ErrorState
        title={t(error === "unavailable" ? "citiesUnavailableTitle" : "citiesErrorTitle")}
        description={t(error === "unavailable" ? "citiesUnavailable" : "citiesError")}
        action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>}
      /> : cities.length === 0 ? <EmptyState title={t("citiesEmptyTitle")} description={t("citiesEmpty")} icon="cities" /> : <>
        <DataTable columns={columns} rows={cities} getRowKey={(city) => city.id} emptyMessage={t("citiesEmpty")} />
        {pageInfo ? <div className="users-pagination">
          <span>{t("citiesTotal").replace("{count}", String(pageInfo.totalElements))}</span>
          <div><Button variant="secondary" disabled={pageInfo.page <= 0} onClick={() => { setLoading(true); setError(null); setPage((current) => Math.max(0, current - 1)); }}>{t("usersPrevious")}</Button>
            <span>{t("usersPage").replace("{current}", String(pageInfo.page + 1)).replace("{total}", String(Math.max(pageInfo.totalPages, 1)))}</span>
            <Button variant="secondary" disabled={!pageInfo.hasNext} onClick={() => { setLoading(true); setError(null); setPage((current) => current + 1); }}>{t("usersNext")}</Button></div>
        </div> : null}
      </>}
    </Card>
  </div>;
}

function translationName(item: { translations: RegionTranslation[] }, locale: AdminLocale): string {
  return item.translations.find((translation) => translation.locale === locale)?.name ?? "—";
}
