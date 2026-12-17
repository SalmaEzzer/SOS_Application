import { useState, type FormEvent } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { authActions, useAuth } from "../app/AuthProvider";
import { useLocale } from "../app/LocaleProvider";
import { ApiError } from "../services/httpClient";
import { Alert, Button, TextField } from "../components/ui";
import { Icon } from "../components/Icon";

type LoginError = "loginForbidden" | "loginUnauthorized" | "loginNetwork" | "loginServer" | "loginRequest" | "loginUnknown";

export function LoginPage() {
  const session = useAuth();
  const { t, direction } = useLocale();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<LoginError | null>(null);
  const [busy, setBusy] = useState(false);

  if (session.status === "authenticated") return <Navigate to="/dashboard" replace />;

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setError(null);
    setBusy(true);
    try {
      await authActions.login(email.trim(), password);
      setPassword("");
      navigate("/dashboard", { replace: true });
    } catch (cause) {
      if (cause instanceof ApiError) {
        setError(cause.code === "forbidden" ? "loginForbidden"
          : cause.code === "unauthorized" ? "loginUnauthorized"
            : cause.code === "network" ? "loginNetwork"
              : cause.code === "server" ? "loginServer"
                : cause.code === "request" ? "loginRequest" : "loginUnknown");
      } else {
        setError("loginUnknown");
      }
      setPassword("");
    } finally {
      setBusy(false);
    }
  };

  return (
    <main className="login-page" dir={direction}>
      <div className="login-orbit login-orbit--one" aria-hidden="true" />
      <div className="login-orbit login-orbit--two" aria-hidden="true" />
      <section className="login-card" aria-labelledby="login-title">
        <div className="login-brand"><span className="brand-mark"><Icon name="pulse" size={23} /></span><span>SOS</span><span className="login-brand__tag">{t("admin")}</span></div>
        <div className="login-heading">
          <span className="eyebrow">{t("admin")}</span>
          <h1 id="login-title">{t("loginTitle")}</h1>
          <p>{t("loginSubtitle")}</p>
        </div>
        <form className="login-form" onSubmit={submit}>
          <TextField
            label={t("email")}
            name="email"
            type="email"
            autoComplete="username"
            required
            maxLength={320}
            value={email}
            onChange={(event) => setEmail(event.currentTarget.value)}
          />
          <TextField
            label={t("password")}
            name="password"
            type="password"
            autoComplete="current-password"
            required
            maxLength={128}
            value={password}
            onChange={(event) => setPassword(event.currentTarget.value)}
          />
          {error ? <Alert>{t(error)}</Alert> : null}
          <Button type="submit" className="login-submit" busy={busy} icon="arrow">
            {busy ? t("loginBusy") : t("login")}
          </Button>
        </form>
        <div className="login-assurance"><Icon name="shield" size={17} /><span>{t("loginSecure")}</span></div>
        <div className="login-footer"><span>© SOS</span><span>Rabat · Salé · Kénitra</span></div>
      </section>
    </main>
  );
}
