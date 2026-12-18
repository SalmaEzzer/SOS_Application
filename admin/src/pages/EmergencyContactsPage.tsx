import { useEffect, useState, type FormEvent } from "react";
import { useLocale } from "../app/LocaleProvider";
import { DataTable, type DataColumn } from "../components/DataTable";
import { Button, Card, EmptyState, ErrorState, LoadingState, StatusBadge, TextField } from "../components/ui";
import { ApiError } from "../services/httpClient";
import { getAdminCities } from "../services/adminCities";
import { getAdminRegions } from "../services/adminRegions";
import { getAdminEmergencySources } from "../services/adminEmergencySources";
import {
  changeAdminEmergencyContactStatus,
  createAdminEmergencyContact,
  getAdminEmergencyContacts,
  getEmergencyServices,
  type EmergencyContactSort,
  updateAdminEmergencyContact,
  verifyAdminEmergencyContact,
} from "../services/adminEmergencyContacts";
import type {
  AdminEmergencyContact,
  AdminCityView,
  AdminLocationView,
  EmergencyContactWrite,
  EmergencyVerificationOutcome,
  EmergencyServiceView,
  ModerationStatus,
  OfficialEmergencySource,
  PageMetadata,
  PublicationStatus,
  VerificationStatus,
} from "../types/api";

const PAGE_SIZE = 20;
const REFERENCE_PAGE_SIZE = 50;

export function EmergencyContactsPage() {
  const { t, locale } = useLocale();
  const [contacts, setContacts] = useState<AdminEmergencyContact[]>([]);
  const [regions, setRegions] = useState<AdminLocationView[]>([]);
  const [services, setServices] = useState<EmergencyServiceView[]>([]);
  const [activeSources, setActiveSources] = useState<OfficialEmergencySource[]>([]);
  const [verifiedSourceByContactId, setVerifiedSourceByContactId] = useState<Record<string, string>>({});
  const [cities, setCities] = useState<AdminCityView[]>([]);
  const [pageInfo, setPageInfo] = useState<PageMetadata | null>(null);
  const [page, setPage] = useState(0);
  const [regionFilter, setRegionFilter] = useState("");
  const [serviceFilter, setServiceFilter] = useState("");
  const [publicationFilter, setPublicationFilter] = useState<PublicationStatus | "">("");
  const [moderationFilter, setModerationFilter] = useState<ModerationStatus | "">("");
  const [verificationFilter, setVerificationFilter] = useState<VerificationStatus | "">("");
  const [sort, setSort] = useState<EmergencyContactSort>("createdAt,desc");
  const [retryCount, setRetryCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<"unavailable" | "general" | null>(null);
  const [referencesLoading, setReferencesLoading] = useState(true);
  const [referencesError, setReferencesError] = useState(false);
  const [sourcesLoading, setSourcesLoading] = useState(true);
  const [sourcesError, setSourcesError] = useState(false);
  const [formMode, setFormMode] = useState<"create" | "edit" | null>(null);
  const [formContact, setFormContact] = useState<AdminEmergencyContact | null>(null);
  const [formRegionId, setFormRegionId] = useState("");
  const [formServiceId, setFormServiceId] = useState("");
  const [formCityId, setFormCityId] = useState("");
  const [citiesLoading, setCitiesLoading] = useState(false);
  const [citiesError, setCitiesError] = useState(false);
  const [formError, setFormError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [actionError, setActionError] = useState(false);
  const [verificationContact, setVerificationContact] = useState<AdminEmergencyContact | null>(null);
  const [verificationSaving, setVerificationSaving] = useState(false);
  const [verificationFormError, setVerificationFormError] = useState(false);
  const [verificationError, setVerificationError] = useState(false);
  const [workflowContact, setWorkflowContact] = useState<AdminEmergencyContact | null>(null);
  const [workflowTarget, setWorkflowTarget] = useState<PublicationStatus | "">("");
  const [workflowReason, setWorkflowReason] = useState("");
  const [workflowSaving, setWorkflowSaving] = useState(false);
  const [workflowFormError, setWorkflowFormError] = useState(false);
  const [workflowError, setWorkflowError] = useState<"general" | "conflict" | null>(null);

  useEffect(() => {
    let active = true;
    getAdminEmergencyContacts({
      page,
      size: PAGE_SIZE,
      sort,
      ...(regionFilter ? { regionId: regionFilter } : {}),
      ...(serviceFilter ? { serviceId: serviceFilter } : {}),
      ...(publicationFilter ? { publicationStatus: publicationFilter } : {}),
      ...(moderationFilter ? { moderationStatus: moderationFilter } : {}),
      ...(verificationFilter ? { verificationStatus: verificationFilter } : {}),
    }).then((result) => {
      if (!active) return;
      setContacts(result.content);
      setPageInfo(result.page);
    }).catch((cause: unknown) => {
      if (!active) return;
      setError(cause instanceof ApiError && cause.status === 404 ? "unavailable" : "general");
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [page, regionFilter, serviceFilter, publicationFilter, moderationFilter, verificationFilter, sort, retryCount]);

  useEffect(() => {
    let active = true;
    setReferencesLoading(true);
    setReferencesError(false);
    Promise.all([loadAllRegions(), getEmergencyServices(locale)]).then(([loadedRegions, loadedServices]) => {
      if (!active) return;
      setRegions(loadedRegions);
      setServices(loadedServices);
    }).catch(() => {
      if (active) setReferencesError(true);
    }).finally(() => {
      if (active) setReferencesLoading(false);
    });
    return () => { active = false; };
  }, [locale, retryCount]);

  useEffect(() => {
    let active = true;
    setSourcesLoading(true);
    setSourcesError(false);
    loadActiveSources().then((loadedSources) => {
      if (active) setActiveSources(loadedSources);
    }).catch(() => {
      if (active) setSourcesError(true);
    }).finally(() => {
      if (active) setSourcesLoading(false);
    });
    return () => { active = false; };
  }, [retryCount]);

  useEffect(() => {
    if (!formMode || !formRegionId) {
      setCities([]);
      setCitiesError(false);
      setCitiesLoading(false);
      return;
    }
    let active = true;
    setCitiesLoading(true);
    setCitiesError(false);
    loadCitiesForRegion(formRegionId).then((result) => {
      if (active) setCities(result);
    }).catch(() => {
      if (active) setCitiesError(true);
    }).finally(() => {
      if (active) setCitiesLoading(false);
    });
    return () => { active = false; };
  }, [formMode, formRegionId]);

  const reload = () => {
    setLoading(true);
    setError(null);
    setActionError(false);
    setVerificationError(false);
    setWorkflowError(null);
    setRetryCount((count) => count + 1);
  };

  const startCreate = () => {
    setFormMode("create");
    setFormContact(null);
    setFormRegionId("");
    setFormServiceId("");
    setFormCityId("");
    setFormError(false);
    setActionError(false);
  };

  const startEdit = (contact: AdminEmergencyContact) => {
    setFormMode("edit");
    setFormContact(contact);
    setFormRegionId("");
    setFormServiceId("");
    setFormCityId("");
    setFormError(false);
    setActionError(false);
  };

  const startVerification = (contact: AdminEmergencyContact) => {
    setVerificationContact(contact);
    setVerificationFormError(false);
    setVerificationError(false);
    setActionError(false);
  };

  const startWorkflow = (contact: AdminEmergencyContact) => {
    setWorkflowContact(contact);
    setWorkflowTarget("");
    setWorkflowReason("");
    setWorkflowFormError(false);
    setWorkflowError(null);
    setActionError(false);
  };

  const saveContact = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!formMode || saving) return;
    const phoneNumber = String(new FormData(event.currentTarget).get("phoneNumber") ?? "").trim();
    if (!formRegionId || !formServiceId || !phoneNumber) {
      setFormError(true);
      return;
    }
    const write: EmergencyContactWrite = {
      serviceId: formServiceId,
      regionId: formRegionId,
      cityId: formCityId || null,
      phoneNumber,
    };
    setSaving(true);
    setFormError(false);
    setActionError(false);
    try {
      if (formMode === "create") await createAdminEmergencyContact(write);
      else if (formContact) {
        await updateAdminEmergencyContact(formContact.id, write);
        setVerifiedSourceByContactId((previous) => {
          const next = { ...previous };
          delete next[formContact.id];
          return next;
        });
      }
      setFormMode(null);
      reload();
    } catch {
      setActionError(true);
    } finally {
      setSaving(false);
    }
  };

  const saveVerification = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!verificationContact || verificationSaving) return;
    const form = new FormData(event.currentTarget);
    const officialSourceId = String(form.get("officialSourceId") ?? "");
    const outcome = String(form.get("outcome") ?? "") as EmergencyVerificationOutcome;
    const checkedAtInput = String(form.get("checkedAt") ?? "");
    const validUntilInput = String(form.get("validUntil") ?? "");
    const checkedAt = new Date(checkedAtInput);
    const validUntil = new Date(validUntilInput);
    if (!officialSourceId || !outcome || !checkedAtInput || !validUntilInput || Number.isNaN(checkedAt.getTime()) || Number.isNaN(validUntil.getTime()) || validUntil <= checkedAt) {
      setVerificationFormError(true);
      return;
    }
    setVerificationSaving(true);
    setVerificationFormError(false);
    setVerificationError(false);
    try {
      const latestSources = await loadActiveSources();
      setActiveSources(latestSources);
      if (!latestSources.some((source) => source.id === officialSourceId && source.isActive)) {
        setVerificationError(true);
        return;
      }
      await verifyAdminEmergencyContact(verificationContact.id, {
        officialSourceId,
        outcome,
        checkedAt: checkedAt.toISOString(),
        validUntil: validUntil.toISOString(),
        referenceNote: String(form.get("referenceNote") ?? "").trim() || null,
      });
      setVerifiedSourceByContactId((previous) => {
        const next = { ...previous };
        if (outcome === "CONFIRMED") next[verificationContact.id] = officialSourceId;
        else delete next[verificationContact.id];
        return next;
      });
      setVerificationContact(null);
      reload();
    } catch {
      setVerificationError(true);
    } finally {
      setVerificationSaving(false);
    }
  };

  const canPublish = (contact: AdminEmergencyContact, sourceList = activeSources) => {
    const verifiedSourceId = verifiedSourceByContactId[contact.id];
    return contact.moderationStatus === "APPROVED" &&
      contact.verificationStatus === "VERIFIED" &&
      contact.validUntil !== null && Date.parse(contact.validUntil) > Date.now() &&
      Boolean(verifiedSourceId && sourceList.some((source) => source.id === verifiedSourceId && source.isActive));
  };

  const saveWorkflow = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!workflowContact || workflowSaving) return;
    const reason = workflowReason.trim();
    if (!workflowTarget || !reason || reason.length > 2000) {
      setWorkflowFormError(true);
      return;
    }
    setWorkflowSaving(true);
    setWorkflowFormError(false);
    setWorkflowError(null);
    try {
      if (workflowTarget === "PUBLISHED") {
        const latestSources = await loadActiveSources();
        setActiveSources(latestSources);
        if (!canPublish(workflowContact, latestSources)) {
          setWorkflowError("conflict");
          return;
        }
      }
      await changeAdminEmergencyContactStatus(workflowContact.id, {
        publicationStatus: workflowTarget,
        moderationStatus: workflowContact.moderationStatus,
        verificationStatus: workflowContact.verificationStatus,
        reason,
      });
      setWorkflowContact(null);
      reload();
    } catch (cause: unknown) {
      setWorkflowError(cause instanceof ApiError && cause.status === 409 ? "conflict" : "general");
    } finally {
      setWorkflowSaving(false);
    }
  };

  const changeFilter = <T extends string>(setter: (value: T) => void, value: T) => {
    setLoading(true);
    setError(null);
    setPage(0);
    setter(value);
  };

  const columns: Array<DataColumn<AdminEmergencyContact>> = [
    { key: "phoneNumber", header: t("emergencyContactPhone"), render: (contact) => <span dir="ltr">{contact.phoneNumber}</span> },
    { key: "publicationStatus", header: t("emergencyPublicationStatus"), render: (contact) => <StatusBadge tone={contact.publicationStatus === "PUBLISHED" ? "success" : contact.publicationStatus === "SUSPENDED" ? "warning" : "neutral"}>{t(publicationLabel(contact.publicationStatus))}</StatusBadge> },
    { key: "moderationStatus", header: t("emergencyModerationStatus"), render: (contact) => <StatusBadge tone={contact.moderationStatus === "APPROVED" ? "success" : contact.moderationStatus === "REJECTED" ? "danger" : "warning"}>{t(moderationLabel(contact.moderationStatus))}</StatusBadge> },
    { key: "verificationStatus", header: t("emergencyVerificationStatus"), render: (contact) => <StatusBadge tone={contact.verificationStatus === "VERIFIED" ? "success" : contact.verificationStatus === "EXPIRED" ? "danger" : "warning"}>{t(verificationLabel(contact.verificationStatus))}</StatusBadge> },
    { key: "validUntil", header: t("emergencyValidUntil"), render: (contact) => contact.validUntil ? new Intl.DateTimeFormat(locale, { dateStyle: "medium", timeStyle: "short" }).format(new Date(contact.validUntil)) : t("emergencyNotProvided") },
    { key: "actions", header: t("emergencyActions"), render: (contact) => <div className="regions-row-actions">
      <Button variant="secondary" disabled={referencesLoading || referencesError} onClick={() => startEdit(contact)}>{t("emergencyEdit")}</Button>
      <Button variant="quiet" disabled={sourcesLoading || sourcesError || activeSources.length === 0} onClick={() => startVerification(contact)}>{t("emergencyVerify")}</Button>
      <Button variant="quiet" onClick={() => startWorkflow(contact)}>{t("emergencyWorkflow")}</Button>
    </div> },
  ];

  return <div className="page-stack emergency-contacts-page">
    <div className="users-heading"><div><span className="eyebrow">SOS</span><h1>{t("emergencyContactsTitle")}</h1><p>{t("emergencyContactsDescription")}</p></div>
      <Button disabled={referencesLoading || referencesError} onClick={startCreate}>{t("emergencyContactCreate")}</Button>
    </div>
    {referencesError ? <Card><ErrorState title={t("emergencyReferencesUnavailableTitle")} description={t("emergencyReferencesUnavailable")} action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>} /></Card> : null}
    {sourcesError ? <Card><ErrorState title={t("emergencySourcesUnavailableTitle")} description={t("emergencySourcesUnavailable")} action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>} /></Card> : null}
    {!sourcesLoading && !sourcesError && activeSources.length === 0 ? <Card><p>{t("emergencyNoActiveSources")}</p></Card> : null}
    {actionError ? <Card><ErrorState title={t("emergencySaveErrorTitle")} description={t("emergencySaveError")} /></Card> : null}
    {formMode ? <Card className="regions-form-card">
      <h2>{t(formMode === "create" ? "emergencyContactCreateTitle" : "emergencyContactEditTitle")}</h2>
      {formMode === "edit" ? <p>{t("emergencyEditRelationsNote")}</p> : null}
      {formError ? <p className="field__error" role="alert">{t("emergencyFormRequired")}</p> : null}
      {citiesError ? <p className="field__error" role="alert">{t("emergencyCitiesUnavailable")}</p> : null}
      <form className="emergency-contact-form" onSubmit={(event) => void saveContact(event)}>
        <label className="field"><span>{t("emergencyRegion")}</span><select value={formRegionId} onChange={(event) => { setFormRegionId(event.currentTarget.value); setFormCityId(""); }}>
          <option value="">{t("emergencyChooseRegion")}</option>
          {regions.map((region) => <option key={region.id} value={region.id}>{translationName(region, locale)}</option>)}
        </select></label>
        <label className="field"><span>{t("emergencyService")}</span><select value={formServiceId} onChange={(event) => setFormServiceId(event.currentTarget.value)}>
          <option value="">{t("emergencyChooseService")}</option>
          {services.map((service) => <option key={service.id} value={service.id}>{service.name}</option>)}
        </select></label>
        <label className="field"><span>{t("emergencyCityOptional")}</span><select value={formCityId} disabled={!formRegionId || citiesLoading || citiesError} onChange={(event) => setFormCityId(event.currentTarget.value)}>
          <option value="">{t("emergencyNoCity")}</option>
          {cities.map((city) => <option key={city.id} value={city.id}>{translationName(city, locale)}</option>)}
        </select></label>
        <TextField label={t("emergencyContactPhone")} name="phoneNumber" type="tel" maxLength={32} required dir="ltr" defaultValue={formContact?.phoneNumber ?? ""} />
        <div className="regions-form-actions"><Button type="submit" busy={saving}>{t("regionsSave")}</Button><Button type="button" variant="secondary" disabled={saving} onClick={() => setFormMode(null)}>{t("regionsCancel")}</Button></div>
      </form>
    </Card> : null}
    {verificationContact ? <Card className="regions-form-card">
      <h2>{t("emergencyVerificationTitle")}</h2>
      <p>{t("emergencyVerificationHistoryNote")}</p>
      {verificationFormError ? <p className="field__error" role="alert">{t("emergencyVerificationFormError")}</p> : null}
      {verificationError ? <ErrorState title={t("emergencyVerifyErrorTitle")} description={t("emergencyVerifyError")} /> : null}
      <form className="emergency-workflow-form" onSubmit={(event) => void saveVerification(event)}>
        <label className="field"><span>{t("emergencyOfficialSource")}</span><select name="officialSourceId" defaultValue="">
          <option value="">{t("emergencyChooseOfficialSource")}</option>
          {activeSources.filter((source) => source.isActive).map((source) => <option key={source.id} value={source.id}>{source.sourceName} · {source.authority}</option>)}
        </select></label>
        <label className="field"><span>{t("emergencyVerificationOutcome")}</span><select name="outcome" defaultValue="">
          <option value="">{t("emergencyChooseOutcome")}</option>
          <option value="CONFIRMED">{t("emergencyOutcomeConfirmed")}</option>
          <option value="NOT_CONFIRMED">{t("emergencyOutcomeNotConfirmed")}</option>
          <option value="UNREACHABLE">{t("emergencyOutcomeUnreachable")}</option>
        </select></label>
        <TextField label={t("emergencyCheckedAt")} name="checkedAt" type="datetime-local" required />
        <TextField label={t("emergencyValidUntil")} name="validUntil" type="datetime-local" required />
        <TextField label={t("emergencyReferenceNote")} name="referenceNote" maxLength={2000} />
        <div className="regions-form-actions"><Button type="submit" busy={verificationSaving}>{t("emergencySaveVerification")}</Button><Button type="button" variant="secondary" disabled={verificationSaving} onClick={() => setVerificationContact(null)}>{t("regionsCancel")}</Button></div>
      </form>
    </Card> : null}
    {workflowContact ? <Card className="regions-form-card">
      <h2>{t("emergencyWorkflowTitle")}</h2>
      {workflowError ? <ErrorState title={t(workflowError === "conflict" ? "emergencyWorkflowConflictTitle" : "emergencyWorkflowErrorTitle")} description={t(workflowError === "conflict" ? "emergencyWorkflowConflict" : "emergencyWorkflowError")} action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>} /> : null}
      {workflowFormError ? <p className="field__error" role="alert">{t("emergencyWorkflowFormError")}</p> : null}
      <p>{t("emergencyWorkflowPreservesStatuses")}</p>
      <form className="emergency-workflow-form" onSubmit={(event) => void saveWorkflow(event)}>
        <label className="field"><span>{t("emergencyPublicationStatus")}</span><select value={workflowTarget} onChange={(event) => setWorkflowTarget(event.currentTarget.value as PublicationStatus | "")}>
          <option value="">{t("emergencyChoosePublicationStatus")}</option>
          {(["PUBLISHED", "SUSPENDED", "ARCHIVED"] as const).filter((status) => status !== workflowContact.publicationStatus).map((status) => <option key={status} value={status} disabled={status === "PUBLISHED" && !canPublish(workflowContact)}>{t(publicationLabel(status))}</option>)}
        </select></label>
        {!canPublish(workflowContact) ? <p>{t("emergencyPublishRequirements")}</p> : null}
        <TextField label={t("emergencyWorkflowReason")} name="reason" maxLength={2000} required value={workflowReason} onChange={(event) => setWorkflowReason(event.currentTarget.value)} />
        <div className="regions-form-actions"><Button type="submit" busy={workflowSaving}>{t("emergencyConfirmWorkflow")}</Button><Button type="button" variant="secondary" disabled={workflowSaving} onClick={() => setWorkflowContact(null)}>{t("regionsCancel")}</Button></div>
      </form>
    </Card> : null}
    <Card className="regions-panel">
      <div className="emergency-contact-filters">
        <label className="field"><span>{t("emergencyRegionFilter")}</span><select value={regionFilter} disabled={referencesLoading || referencesError} onChange={(event) => changeFilter(setRegionFilter, event.currentTarget.value)}>
          <option value="">{t("emergencyAllRegions")}</option>{regions.map((region) => <option key={region.id} value={region.id}>{translationName(region, locale)}</option>)}
        </select></label>
        <label className="field"><span>{t("emergencyServiceFilter")}</span><select value={serviceFilter} disabled={referencesLoading || referencesError} onChange={(event) => changeFilter(setServiceFilter, event.currentTarget.value)}>
          <option value="">{t("emergencyAllServices")}</option>{services.map((service) => <option key={service.id} value={service.id}>{service.name}</option>)}
        </select></label>
        <StatusFilter label={t("emergencyPublicationStatus")} value={publicationFilter} onChange={(value) => changeFilter(setPublicationFilter, value)} values={["DRAFT", "PUBLISHED", "SUSPENDED", "ARCHIVED"]} labelFor={(value) => t(publicationLabel(value))} allLabel={t("emergencyAllStatuses")} />
        <StatusFilter label={t("emergencyModerationStatus")} value={moderationFilter} onChange={(value) => changeFilter(setModerationFilter, value)} values={["PENDING", "APPROVED", "REJECTED"]} labelFor={(value) => t(moderationLabel(value))} allLabel={t("emergencyAllStatuses")} />
        <StatusFilter label={t("emergencyVerificationStatus")} value={verificationFilter} onChange={(value) => changeFilter(setVerificationFilter, value)} values={["UNVERIFIED", "PENDING", "VERIFIED", "EXPIRED"]} labelFor={(value) => t(verificationLabel(value))} allLabel={t("emergencyAllStatuses")} />
        <label className="field"><span>{t("emergencySort")}</span><select value={sort} onChange={(event) => changeFilter(setSort, event.currentTarget.value as EmergencyContactSort)}>
          <option value="createdAt,desc">{t("emergencySortNewest")}</option><option value="createdAt,asc">{t("emergencySortOldest")}</option><option value="validUntil,asc">{t("emergencySortValidityAsc")}</option><option value="validUntil,desc">{t("emergencySortValidityDesc")}</option>
        </select></label>
      </div>
      {loading ? <LoadingState label={t("loading")} /> : error ? <ErrorState
        title={t(error === "unavailable" ? "emergencyContactsUnavailableTitle" : "emergencyContactsErrorTitle")}
        description={t(error === "unavailable" ? "emergencyContactsUnavailable" : "emergencyContactsError")}
        action={<Button variant="secondary" onClick={reload}>{t("retry")}</Button>}
      /> : contacts.length === 0 ? <EmptyState title={t("emergencyContactsEmptyTitle")} description={t("emergencyContactsEmpty")} icon="emergency" /> : <>
        <DataTable columns={columns} rows={contacts} getRowKey={(contact) => contact.id} emptyMessage={t("emergencyContactsEmpty")} />
        {pageInfo ? <div className="users-pagination">
          <span>{t("emergencyContactsTotal").replace("{count}", String(pageInfo.totalElements))}</span>
          <div><Button variant="secondary" disabled={pageInfo.page <= 0} onClick={() => { setLoading(true); setError(null); setPage((current) => Math.max(0, current - 1)); }}>{t("usersPrevious")}</Button>
            <span>{t("usersPage").replace("{current}", String(pageInfo.page + 1)).replace("{total}", String(Math.max(pageInfo.totalPages, 1)))}</span>
            <Button variant="secondary" disabled={!pageInfo.hasNext} onClick={() => { setLoading(true); setError(null); setPage((current) => current + 1); }}>{t("usersNext")}</Button></div>
        </div> : null}
      </>}
    </Card>
  </div>;
}

function StatusFilter<T extends string>({ label, value, onChange, values, labelFor, allLabel }: {
  label: string;
  value: T | "";
  onChange: (value: T | "") => void;
  values: readonly T[];
  labelFor: (value: T) => string;
  allLabel: string;
}) {
  return <label className="field"><span>{label}</span><select value={value} onChange={(event) => onChange(event.currentTarget.value as T | "")}>
    <option value="">{allLabel}</option>{values.map((item) => <option key={item} value={item}>{labelFor(item)}</option>)}
  </select></label>;
}

async function loadAllRegions(): Promise<AdminLocationView[]> {
  const first = await getAdminRegions({ page: 0, size: REFERENCE_PAGE_SIZE, sort: "name,asc" });
  const rest = await Promise.all(Array.from({ length: Math.max(0, first.page.totalPages - 1) }, (_, index) =>
    getAdminRegions({ page: index + 1, size: REFERENCE_PAGE_SIZE, sort: "name,asc" }),
  ));
  return [...first.content, ...rest.flatMap((result) => result.content)];
}

async function loadActiveSources(): Promise<OfficialEmergencySource[]> {
  const first = await getAdminEmergencySources({ page: 0, size: REFERENCE_PAGE_SIZE, sort: "sourceName,asc", active: true });
  const rest = await Promise.all(Array.from({ length: Math.max(0, first.page.totalPages - 1) }, (_, index) =>
    getAdminEmergencySources({ page: index + 1, size: REFERENCE_PAGE_SIZE, sort: "sourceName,asc", active: true }),
  ));
  return [...first.content, ...rest.flatMap((result) => result.content)].filter((source) => source.isActive);
}

async function loadCitiesForRegion(regionId: string) {
  const first = await getAdminCities({ page: 0, size: REFERENCE_PAGE_SIZE, sort: "name,asc", regionId });
  const rest = await Promise.all(Array.from({ length: Math.max(0, first.page.totalPages - 1) }, (_, index) =>
    getAdminCities({ page: index + 1, size: REFERENCE_PAGE_SIZE, sort: "name,asc", regionId }),
  ));
  return [...first.content, ...rest.flatMap((result) => result.content)];
}

function translationName(item: { translations: AdminLocationView["translations"] }, locale: "fr-MA" | "ar-MA"): string {
  return item.translations.find((translation) => translation.locale === locale)?.name ?? "—";
}

function publicationLabel(status: PublicationStatus): "emergencyPublicationDraft" | "emergencyPublicationPublished" | "emergencyPublicationSuspended" | "emergencyPublicationArchived" {
  const labels = { DRAFT: "emergencyPublicationDraft", PUBLISHED: "emergencyPublicationPublished", SUSPENDED: "emergencyPublicationSuspended", ARCHIVED: "emergencyPublicationArchived" } as const;
  return labels[status];
}

function moderationLabel(status: ModerationStatus): "emergencyModerationPending" | "emergencyModerationApproved" | "emergencyModerationRejected" {
  const labels = { PENDING: "emergencyModerationPending", APPROVED: "emergencyModerationApproved", REJECTED: "emergencyModerationRejected" } as const;
  return labels[status];
}

function verificationLabel(status: VerificationStatus): "emergencyVerificationUnverified" | "emergencyVerificationPending" | "emergencyVerificationVerified" | "emergencyVerificationExpired" {
  const labels = { UNVERIFIED: "emergencyVerificationUnverified", PENDING: "emergencyVerificationPending", VERIFIED: "emergencyVerificationVerified", EXPIRED: "emergencyVerificationExpired" } as const;
  return labels[status];
}
