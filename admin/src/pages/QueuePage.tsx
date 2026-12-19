import { useEffect, useState } from "react";
import { useLocale } from "../app/LocaleProvider";
import { Card, Button } from "../components/ui";
import { apiRequest } from "../services/httpClient";
import type { PageResponse } from "../types/api";

type Module = "resources" | "categories" | "proposals" | "reports";
type Entry = {
  id: string; name?: string; code?: string; description?: string;
  status?: string; moderationStatus?: string; publicationStatus?: string;
  verificationStatus?: string; reportType?: string; operation?: string;
  proposedData?: Record<string, unknown>; resourceId?: string; emergencyContactId?: string;
};

export function QueuePage({module}: {module: Module}) {
  const {locale, t} = useLocale();
  const ar = locale === "ar-MA";
  const [page, setPage] = useState(0);
  const [refresh, setRefresh] = useState(0);
  const [data, setData] = useState<PageResponse<Entry>>();
  const [failure, setFailure] = useState(false);
  const [busy, setBusy] = useState(false);
  const base = "/admin/" + module;
  useEffect(() => {
    let active = true;
    apiRequest<PageResponse<Entry>>(base + "?page=" + page + "&size=20", {headers: {"Accept-Language":locale}})
      .then(result => { if (active) setData(result); })
      .catch(() => { if (active) setFailure(true); });
    return () => { active = false; };
  }, [base, page, refresh, locale]);
  function reload(next = page) {
    setFailure(false); setData(undefined); setPage(next); setRefresh(v => v+1);
  }
  async function submit(path: string, payload?: unknown, method = "POST") {
    if (busy) return;
    setBusy(true);
    try {
      await apiRequest(base + path, {method, body: JSON.stringify(payload)});
      reload();
    } catch { setFailure(true); }
    finally { setBusy(false); }
  }
  function review(row: Entry, action: string) {
    const reason = window.prompt(action + " — " + (ar ? "السبب" : "Motif de la décision"))?.trim();
    if (!reason) return;
    const path = "/" + encodeURIComponent(row.id);
    if (module === "reports") {
      void submit(path + "/review", {status:action, resolutionNote:reason});
    } else if (action === "IN_REVIEW") {
      void submit(path + "/in-review?reason=" + encodeURIComponent(reason));
    } else {
      void submit(path + "/review", {decision:action, reason});
    }
  }
  function addResource() {
    const cityId = window.prompt(ar ? "معرّف المدينة" : "Identifiant de la ville")?.trim();
    if (!cityId) return;
    const categoryId = window.prompt(ar ? "معرّف الفئة" : "Identifiant de la catégorie")?.trim();
    if (!categoryId) return;
    const fr = window.prompt("Nom en français")?.trim();
    const arabic = window.prompt("الاسم بالعربية")?.trim();
    if (fr && arabic) void submit("", {cityId,categoryIds:[categoryId],
      translations:[{locale:"fr-MA",name:fr},{locale:"ar-MA",name:arabic}]});
  }
  function verify(row: Entry) {
    const sourceId = window.prompt(ar ? "معرّف مصدر التحقق" : "Identifiant de la source de vérification")?.trim();
    if (!sourceId) return;
    const outcome = window.prompt("CONFIRMED / NOT_CONFIRMED / UNREACHABLE")?.trim();
    if (!outcome || !["CONFIRMED","NOT_CONFIRMED","UNREACHABLE"].includes(outcome)) return;
    const checked = window.prompt(ar ? "تاريخ التحقق ISO 8601" : "Date effective de vérification ISO 8601");
    const end = window.prompt(ar ? "نهاية الصلاحية ISO 8601" : "Fin de validité ISO 8601");
    if (!checked || !end) return;
    if (!(Date.parse(checked) <= Date.now() && Date.parse(end) > Date.parse(checked))) {
      setFailure(true); return;
    }
    void submit("/"+encodeURIComponent(row.id)+"/verifications", {sourceId,outcome,
      checkedAt:new Date(checked).toISOString(),validUntil:new Date(end).toISOString()});
  }
  function publish(row: Entry) {
    const reason = window.prompt(ar ? "سبب الموافقة والنشر" : "Motif de la publication")?.trim();
    if (reason && row.verificationStatus === "VERIFIED") {
      void submit("/"+encodeURIComponent(row.id)+"/status",{publicationStatus:"PUBLISHED",
        moderationStatus:"APPROVED",verificationStatus:row.verificationStatus,reason},"PUT");
    }
  }
  function addCategory() {
    const code = window.prompt("Code")?.trim();
    if (!code) return;
    const fr = window.prompt("Nom en français")?.trim();
    const arabic = window.prompt("الاسم بالعربية")?.trim();
    if (fr && arabic) void submit("", {code, isActive:true, sortOrder:0,
      translations:[{locale:"fr-MA", name:fr}, {locale:"ar-MA", name:arabic}]});
  }
  return <div className="page-stack">
    <Card><h2>{t(module)}</h2>
      <Button disabled={busy} onClick={() => reload()}>{ar ? "تحديث" : "Actualiser"}</Button>
      {module === "categories" && <Button disabled={busy} onClick={addCategory}>{ar ? "إضافة" : "Ajouter"}</Button>}
      {module === "resources" && <Button disabled={busy} onClick={addResource}>{ar ? "مسودة جديدة" : "Nouveau brouillon"}</Button>}
      {failure && <p role="alert">{ar ? "تعذر إتمام العملية" : "Opération impossible. Vérifiez les données et vos droits."}</p>}
      {!failure && !data && <p>…</p>}
      {data?.content.length === 0 && <p>{t("noData")}</p>}
    </Card>
    {data?.content.map(row => <Card key={row.id}>
      <h3>{row.name || row.reportType || row.operation || row.id}</h3>
      <p>{[row.code,row.status,row.moderationStatus,row.publicationStatus,row.verificationStatus].filter(Boolean).join(" · ")}</p>
      <small>{row.id}</small>
      {module === "resources" && row.publicationStatus !== "ARCHIVED" &&
        <Button disabled={busy} onClick={() => verify(row)}>{ar ? "تسجيل تحقق" : "Enregistrer une vérification"}</Button>}
      {module === "resources" && row.publicationStatus === "DRAFT" && row.verificationStatus === "VERIFIED" &&
        <Button disabled={busy} onClick={() => publish(row)}>{ar ? "موافقة ونشر" : "Approuver et publier"}</Button>}
      <p>{row.description}</p>
      <small>{row.resourceId || row.emergencyContactId}</small>
      {row.proposedData && <details><summary>{t("proposals")}</summary><pre style={{whiteSpace:"pre-wrap"}}>{JSON.stringify(row.proposedData,null,2)}</pre></details>}
      {module === "proposals" && row.moderationStatus === "SUBMITTED" &&
        <Button disabled={busy} onClick={() => review(row,"IN_REVIEW")}>{ar ? "مراجعة" : "Examiner"}</Button>}
      {module === "proposals" && row.moderationStatus === "IN_REVIEW" &&
        <><Button disabled={busy} onClick={() => review(row,"ACCEPTED")}>{ar ? "قبول" : "Accepter"}</Button>
        <Button disabled={busy} onClick={() => review(row,"REJECTED")}>{ar ? "رفض" : "Rejeter"}</Button></>}
      {module === "reports" && row.status === "OPEN" &&
        <Button disabled={busy} onClick={() => submit("/"+encodeURIComponent(row.id)+"/review",{status:"IN_REVIEW"})}>{ar ? "مراجعة" : "Examiner"}</Button>}
      {module === "reports" && row.status === "IN_REVIEW" &&
        <><Button disabled={busy} onClick={() => review(row,"RESOLVED")}>{ar ? "حل" : "Résoudre"}</Button>
        <Button disabled={busy} onClick={() => review(row,"DISMISSED")}>{ar ? "إغلاق" : "Classer"}</Button></>}
    </Card>)}
    <div><Button disabled={busy || page === 0} onClick={() => reload(page-1)}>{ar ? "السابق" : "Précédent"}</Button>
      <Button disabled={busy || !data?.page.hasNext} onClick={() => reload(page+1)}>{ar ? "التالي" : "Suivant"}</Button></div>
  </div>;
}
