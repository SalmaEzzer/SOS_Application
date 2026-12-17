import { useEffect, type ButtonHTMLAttributes, type InputHTMLAttributes, type PropsWithChildren, type HTMLAttributes, type ReactNode } from "react";
import { Icon, type IconName } from "./Icon";

type ButtonVariant = "primary" | "secondary" | "danger" | "quiet";
interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  icon?: IconName;
  busy?: boolean;
}

export function Button({ variant = "primary", icon, busy = false, children, className = "", disabled, ...props }: ButtonProps) {
  return (
    <button className={`button button--${variant} ${className}`} disabled={disabled || busy} {...props}>
      {busy ? <span className="spinner spinner--small" aria-hidden="true" /> : icon ? <Icon name={icon} size={18} /> : null}
      {children}
    </button>
  );
}

interface TextFieldProps extends InputHTMLAttributes<HTMLInputElement> {
  label: string;
  hint?: string;
  error?: string;
}

export function TextField({ label, hint, error, id, ...props }: TextFieldProps) {
  const inputId = id ?? props.name ?? label.toLowerCase().replaceAll(" ", "-");
  const describedBy = [hint && `${inputId}-hint`, error && `${inputId}-error`].filter(Boolean).join(" ");
  return (
    <div className="field">
      <label htmlFor={inputId}>{label}</label>
      <input id={inputId} aria-invalid={error ? true : undefined} aria-describedby={describedBy || undefined} {...props} />
      {hint ? <span className="field__hint" id={`${inputId}-hint`}>{hint}</span> : null}
      {error ? <span className="field__error" id={`${inputId}-error`}>{error}</span> : null}
    </div>
  );
}

export function Card({ children, className = "", ...props }: PropsWithChildren<{ className?: string } & HTMLAttributes<HTMLDivElement>>) {
  return <section className={`card ${className}`} {...props}>{children}</section>;
}

type BadgeTone = "success" | "warning" | "danger" | "neutral" | "info";
export function StatusBadge({ tone = "neutral", children }: PropsWithChildren<{ tone?: BadgeTone }>) {
  return <span className={`status-badge status-badge--${tone}`}><span className="status-badge__dot" aria-hidden="true" />{children}</span>;
}

export function Alert({ tone = "error", title, children }: PropsWithChildren<{ tone?: "error" | "info" | "success"; title?: string }>) {
  return <div className={`alert alert--${tone}`} role={tone === "error" ? "alert" : "status"}>
    <span className="alert__icon" aria-hidden="true">{tone === "error" ? "!" : tone === "success" ? "✓" : "i"}</span>
    <span><strong>{title}</strong>{children ? <span className="alert__body">{children}</span> : null}</span>
  </div>;
}

export function LoadingState({ label }: { label: string }) {
  return <div className="state-block" role="status"><span className="spinner" aria-hidden="true" /><span>{label}</span></div>;
}

export function EmptyState({ title, description, icon = "resources" }: { title: string; description: string; icon?: IconName }) {
  return <div className="empty-state"><span className="empty-state__icon"><Icon name={icon} size={25} /></span><h3>{title}</h3><p>{description}</p></div>;
}

export function ErrorState({ title, description, action }: { title: string; description: string; action?: ReactNode }) {
  return <div className="error-state"><span className="error-state__mark" aria-hidden="true">!</span><h3>{title}</h3><p>{description}</p>{action}</div>;
}

export function ConfirmDialog({ title, description, confirmLabel, onConfirm, onClose }: {
  title: string; description: string; confirmLabel: string; onConfirm: () => void; onClose: () => void;
}) {
  useEffect(() => {
    const closeOnEscape = (event: KeyboardEvent) => { if (event.key === "Escape") onClose(); };
    document.addEventListener("keydown", closeOnEscape);
    return () => document.removeEventListener("keydown", closeOnEscape);
  }, [onClose]);
  return <div className="dialog-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) onClose(); }}>
    <section className="dialog" role="dialog" aria-modal="true" aria-labelledby="dialog-title" aria-describedby="dialog-description">
      <button className="icon-button dialog__close" type="button" aria-label="Fermer" onClick={onClose}><Icon name="close" /></button>
      <h2 id="dialog-title">{title}</h2><p id="dialog-description">{description}</p>
      <div className="dialog__actions"><Button variant="secondary" onClick={onClose}>Annuler</Button><Button variant="danger" onClick={onConfirm}>{confirmLabel}</Button></div>
    </section>
  </div>;
}
