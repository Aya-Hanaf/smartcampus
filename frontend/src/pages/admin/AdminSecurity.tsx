import { useState } from "react";
import { getSecurityEvents, unlockUser, type SecurityEvent } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";
import { dayText, timeText } from "../../utils/dates";

const LABELS: Record<string, string> = {
    LOGIN_FAILED_3_TIMES: "Compte verrouillé",
    ROLE_CHANGED: "Rôle modifié",
    ACCOUNT_CREATED: "Compte créé",
    PASSWORD_RESET: "Mot de passe réinitialisé",
    EMAIL_VERIFIED: "E-mail confirmé",
    PASSWORD_CHANGED: "Mot de passe changé",
};

/** SC-56 : journal de sécurité. SC-57 : déverrouiller un compte. */
export default function AdminSecurity() {
    const { result, reload } = useApiData(getSecurityEvents);
    const [onlyLocked, setOnlyLocked] = useState(false);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>(null);

    async function unlock(event: SecurityEvent) {
        if (event.userId === null) return;
        setBusy(true);
        setError(null);
        setInfo(null);
        try {
            await unlockUser(event.userId);
            setInfo(`Le compte de ${event.userFullName ?? event.userEmail} est déverrouillé.`);
            await reload();
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    const all = result.status === "ready" ? result.data : [];
    const isLock = (event: SecurityEvent) => event.type === "LOGIN_FAILED_3_TIMES";
    const events = all.filter((event) => !onlyLocked || (isLock(event) && event.userLocked))
        .sort((a, b) => b.at.localeCompare(a.at));

    return (
        <>
            <h1 className="title title-center">Journal de sécurité</h1>
            {info && <p className="alert alert-success" role="status">{info}</p>}
            {error && <p className="alert alert-error" role="alert">{error}</p>}
            <ApiState result={result} />
            {result.status === "ready" && (
                <>
                    <div className="admin-tabs" style={{ marginTop: 32 }}>
                        <div className="tabs" role="group" aria-label="Événements affichés">
                            <button type="button" className={`tab${onlyLocked ? "" : " active"}`} aria-pressed={!onlyLocked} onClick={() => setOnlyLocked(false)}>Tout</button>
                            <button type="button" className={`tab${onlyLocked ? " active" : ""}`} aria-pressed={onlyLocked} onClick={() => setOnlyLocked(true)}>À déverrouiller</button>
                        </div>
                    </div>
                    {events.length === 0 && (
                        <div className="card state"><p className="muted">{onlyLocked ? "Aucun compte verrouillé." : "Aucun événement pour le moment."}</p></div>
                    )}
                    <section className="cards" aria-label="Événements">
                        {events.map((event) => (
                            <article className="card admin-card" key={event.id}>
                                <div>
                                    <span className={`badge ${isLock(event) ? "badge-red" : "badge-blue"}`}>{LABELS[event.type] ?? event.type}</span>
                                    <h2 className="subheading" style={{ marginTop: 20 }}>{event.userFullName ?? "Compte inconnu"}</h2>
                                    {event.userEmail && <p className="muted">{event.userEmail}</p>}
                                    {event.details && <p className="muted small">{event.details}</p>}
                                </div>
                                <div>
                                    <p className="muted small" style={{ marginTop: 0 }}>{dayText(event.at)} à {timeText(event.at)}</p>
                                    {isLock(event) && event.userLocked && (
                                        <div className="row" style={{ marginTop: 16 }}>
                                            <button type="button" className="btn btn-line" disabled={busy} onClick={() => unlock(event)}>Déverrouiller</button>
                                        </div>
                                    )}
                                </div>
                            </article>
                        ))}
                    </section>
                </>
            )}
        </>
    );
}
