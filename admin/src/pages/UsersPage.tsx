import { useEffect, useState, type FormEvent } from "react";
import { Link, useParams } from "react-router-dom";
import { useLocale } from "../app/LocaleProvider";
import { DataTable, type DataColumn } from "../components/DataTable";
import { Button, Card, EmptyState, ErrorState, LoadingState, StatusBadge } from "../components/ui";
import { ApiError } from "../services/httpClient";
import { getAdminUser, getAdminUsers } from "../services/adminUsers";
import type { AdminUser, AdminUserDetail, PageMetadata, UserStatus } from "../types/api";

const PAGE_SIZE = 20;

export function UsersPage() {
  const { t, locale } = useLocale();
  const { userId } = useParams();
  const [rows, setRows] = useState<AdminUser[]>([]);
  const [pageInfo, setPageInfo] = useState<PageMetadata | null>(null);
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState<UserStatus | "">("");
  const [searchInput, setSearchInput] = useState("");
  const [search, setSearch] = useState("");
  const [retryCount, setRetryCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<"unavailable" | "general" | null>(null);
  const [selectedUser, setSelectedUser] = useState<AdminUserDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(Boolean(userId));
  const [detailError, setDetailError] = useState<"missing" | "unavailable" | "general" | null>(null);
  const [detailRetry, setDetailRetry] = useState(0);

  useEffect(() => {
    if (!userId) return;
    let active = true;
    getAdminUser(userId).then((user) => {
      if (active) setSelectedUser(user);
    }).catch((cause: unknown) => {
      if (!active) return;
      setDetailError(cause instanceof ApiError && cause.status === 404 ? "missing" : cause instanceof ApiError && cause.code === "request" ? "unavailable" : "general");
    }).finally(() => {
      if (active) setDetailLoading(false);
    });
    return () => { active = false; };
  }, [userId, detailRetry]);

  useEffect(() => {
    let active = true;
    getAdminUsers({
      page,
      size: PAGE_SIZE,
      sort: "createdAt,desc",
      ...(status ? { status } : {}),
      ...(search ? { q: search } : {}),
    }).then((result) => {
      if (!active) return;
      setRows(result.content);
      setPageInfo(result.page);
    }).catch((cause: unknown) => {
      if (!active) return;
      setError(cause instanceof ApiError && cause.status === 404 ? "unavailable" : "general");
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [page, status, search, retryCount]);

  const columns: Array<DataColumn<AdminUser>> = [
    { key: "displayName", header: t("usersName"), render: (user) => <Link className="users-detail-link" to={`/users/${encodeURIComponent(user.id)}`} onClick={() => { setDetailLoading(true); setDetailError(null); }}>{user.displayName || t("usersNotProvided")}</Link> },
    { key: "email", header: t("usersEmail"), render: (user) => user.email || t("usersNotProvided") },
    { key: "status", header: t("usersStatus"), render: (user) => <StatusBadge tone={user.status === "ACTIVE" ? "success" : user.status === "SUSPENDED" ? "warning" : "neutral"}>{t(user.status === "ACTIVE" ? "usersActive" : user.status === "SUSPENDED" ? "usersSuspended" : "usersAnonymized")}</StatusBadge> },
    { key: "preferredLocale", header: t("usersLanguage"), render: (user) => user.preferredLocale === "ar-MA" ? t("arabic") : t("french") },
    { key: "createdAt", header: t("usersCreatedAt"), render: (user) => new Intl.DateTimeFormat(locale, { dateStyle: "medium" }).format(new Date(user.createdAt)) },
  ];

  const applySearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setLoading(true);
    setError(null);
    setPage(0);
    setSearch(searchInput.trim().slice(0, 120));
  };

  const updateStatus = (value: string) => {
    setLoading(true);
    setError(null);
    setPage(0);
    setStatus(value as UserStatus | "");
  };

  if (userId) {
    if (detailLoading) return <div className="page-stack users-page"><h1>{t("usersDetailTitle")}</h1><Card className="users-panel"><LoadingState label={t("loading")} /></Card></div>;
    if (detailError) return <div className="page-stack users-page"><h1>{t("usersDetailTitle")}</h1><Card className="users-panel"><ErrorState
      title={t(detailError === "missing" ? "usersNotFoundTitle" : detailError === "unavailable" ? "usersUnavailableTitle" : "usersErrorTitle")}
      description={t(detailError === "missing" ? "usersNotFound" : detailError === "unavailable" ? "usersUnavailable" : "usersError")}
      action={<div className="users-detail-actions"><Button variant="secondary" onClick={() => { setDetailLoading(true); setDetailError(null); setDetailRetry((count) => count + 1); }}>{t("retry")}</Button><Link className="button button--quiet" to="/users">{t("usersBackToList")}</Link></div>}
    /></Card></div>;
    if (!selectedUser) return null;
    return <UserDetail user={selectedUser} />;
  }

  return <div className="page-stack users-page">
    <div className="users-heading">
      <div><span className="eyebrow">SOS</span><h1>{t("usersTitle")}</h1><p>{t("usersDescription")}</p></div>
    </div>
    <Card className="users-panel">
      <form className="users-filters" onSubmit={applySearch}>
        <label className="field users-search"><span>{t("usersSearch")}</span><input name="q" type="search" maxLength={120} value={searchInput} onChange={(event) => setSearchInput(event.currentTarget.value)} /></label>
        <label className="field users-status-filter"><span>{t("usersStatus")}</span><select value={status} onChange={(event) => updateStatus(event.currentTarget.value)}>
          <option value="">{t("usersAllStatuses")}</option><option value="ACTIVE">{t("usersActive")}</option><option value="SUSPENDED">{t("usersSuspended")}</option><option value="ANONYMIZED">{t("usersAnonymized")}</option>
        </select></label>
        <Button type="submit" variant="secondary">{t("usersSearchAction")}</Button>
      </form>

      {loading ? <LoadingState label={t("loading")} /> : error ? <ErrorState
        title={error === "unavailable" ? t("usersUnavailableTitle") : t("usersErrorTitle")}
        description={error === "unavailable" ? t("usersUnavailable") : t("usersError")}
        action={<Button variant="secondary" onClick={() => { setLoading(true); setError(null); setRetryCount((count) => count + 1); }}>{t("retry")}</Button>}
      /> : rows.length === 0 ? <EmptyState title={t("usersEmptyTitle")} description={t("usersEmpty")} icon="users" /> : <>
        <DataTable columns={columns} rows={rows} getRowKey={(user) => user.id} emptyMessage={t("usersEmpty")} />
        {pageInfo ? <div className="users-pagination">
          <span>{t("usersTotal").replace("{count}", String(pageInfo.totalElements))}</span>
          <div><Button variant="secondary" disabled={pageInfo.page <= 0} onClick={() => { setLoading(true); setError(null); setPage((current) => Math.max(0, current - 1)); }}>{t("usersPrevious")}</Button><span>{t("usersPage").replace("{current}", String(pageInfo.page + 1)).replace("{total}", String(Math.max(pageInfo.totalPages, 1)))}</span><Button variant="secondary" disabled={!pageInfo.hasNext} onClick={() => { setLoading(true); setError(null); setPage((current) => current + 1); }}>{t("usersNext")}</Button></div>
        </div> : null}
      </>}
    </Card>
  </div>;
}

function UserDetail({ user }: { user: AdminUserDetail }) {
  const { t, locale } = useLocale();
  const value = (item: string | null) => item || t("usersNotProvided");
  return <div className="page-stack users-page">
    <div className="users-heading"><div><span className="eyebrow">SOS</span><h1>{t("usersDetailTitle")}</h1><p>{t("usersDetailDescription")}</p></div></div>
    <Card className="users-panel users-detail">
      <dl>
        <div><dt>{t("usersName")}</dt><dd>{value(user.displayName)}</dd></div>
        <div><dt>{t("usersEmail")}</dt><dd>{value(user.email)}</dd></div>
        <div><dt>{t("usersStatus")}</dt><dd>{t(user.status === "ACTIVE" ? "usersActive" : user.status === "SUSPENDED" ? "usersSuspended" : "usersAnonymized")}</dd></div>
        <div><dt>{t("usersLanguage")}</dt><dd>{user.preferredLocale === "ar-MA" ? t("arabic") : t("french")}</dd></div>
        <div><dt>{t("usersCreatedAt")}</dt><dd>{new Intl.DateTimeFormat(locale, { dateStyle: "medium", timeStyle: "short" }).format(new Date(user.createdAt))}</dd></div>
        <div><dt>{t("usersId")}</dt><dd dir="ltr">{user.id}</dd></div>
      </dl>
      <Link className="button button--secondary" to="/users">{t("usersBackToList")}</Link>
    </Card>
  </div>;
}
