import { useCallback, useState } from "react";
import { getSecurityEvents, unlockUser, type SecurityEvent } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import ApiState from "../../components/ApiState";
import ConfirmDialog from "../../components/ConfirmDialog";
import { useApiData } from "../../components/useApiData";

const LABELS: Record<string, string> = {
    LOGIN_FAILED_3_TIMES: "Compte verrouillé",
    ACCOUNT_UNLOCKED: "Compte déverrouillé",
    ROLE_CHANGED: "Rôle modifié",
    ACCOUNT_CREATED: "Compte créé",
    PASSWORD_RESET: "Mot de passe réinitialisé",
    EMAIL_VERIFIED: "E-mail confirmé",
    PASSWORD_CHANGED: "Mot de passe changé",
};

function formatTimestamp(at: string) {
    return `${at.slice(8, 10)}/${at.slice(5, 7)}/${at.slice(0, 4)} à ${at.slice(11, 16)}`;
}

export default function AdminSecurity() {
    const [filter, setFilter] = useState({ page: 0, type: "" });

    return (
        <>
            <h1 className="title title-center">Journal de sécurité</h1>
            <label className="field user-search">
                Type d’événement
                <select className="input" value={filter.type}
                        onChange={(event) => setFilter({ page: 0, type: event.target.value })}>
                    <option value="">Tous les types</option>
                    {Object.entries(LABELS).map(([type, label]) => (
                        <option key={type} value={type}>{label}</option>
                    ))}
                </select>
            </label>
            <SecurityEventList key={`${filter.type}:${filter.page}`}
                               page={filter.page} type={filter.type}
                               onPageChange={(page) => setFilter({ ...filter, page })} />
        </>
    );
}

function SecurityEventList({ page, type, onPageChange }: {
    page: number;
    type: string;
    onPageChange: (page: number) => void;
}) {
    const fetchPage = useCallback(() => getSecurityEvents(page, type), [page, type]);
    const { result, reload } = useApiData(fetchPage);
    const [target, setTarget] = useState<SecurityEvent | null>(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>(null);
    const events = result.status === "ready" ? result.data.events : [];
    const hasNext = result.status === "ready" && result.data.hasNext;

    async function confirmUnlock() {
        if (!target || target.userId === null) return;
        setBusy(true);
        setError(null);
        setInfo(null);
        try {
            await unlockUser(target.userId);
            setTarget(null);
            setInfo("Compte déverrouillé.");
            await reload();
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    return (
        <>
            <ApiState result={result} />
            {info && <p className="alert alert-success" role="status">{info}</p>}
            {result.status === "ready" && events.length === 0 && (
                <div className="card state"><p className="muted">Aucun événement sur cette page.</p></div>
            )}
            {events.length > 0 && (
                <section className="cards" aria-label="Événements de sécurité">
                    {events.map((event) => (
                        <article className="card admin-card" key={event.id}>
                            <div>
                                <span className={`badge ${event.type === "LOGIN_FAILED_3_TIMES" ? "badge-red" : "badge-blue"}`}>
                                    {LABELS[event.type] ?? event.type}
                                </span>
                                <h2 className="subheading" style={{ marginTop: 20 }}>
                                    {event.userFullName ?? event.userEmail ?? "Compte non renseigné"}
                                </h2>
                                {event.userFullName && event.userEmail && <p className="muted">{event.userEmail}</p>}
                                <p className="muted">{event.details ?? "Aucun message."}</p>
                            </div>
                            <div className="row event-foot">
                                <time className="muted small" dateTime={event.at}>{formatTimestamp(event.at)}</time>
                                {event.type === "LOGIN_FAILED_3_TIMES" && event.userLocked && event.userId !== null && (
                                    <button type="button" className="btn btn-line" disabled={busy}
                                            onClick={() => { setError(null); setInfo(null); setTarget(event); }}>
                                        Déverrouiller
                                    </button>
                                )}
                            </div>
                        </article>
                    ))}
                </section>
            )}
            {(page > 0 || hasNext) && (
                <nav className="row" aria-label="Pages du journal">
                    <button type="button" className="btn btn-line" disabled={page === 0}
                            onClick={() => onPageChange(page - 1)}>Précédente</button>
                    <span>Page {page + 1}</span>
                    <button type="button" className="btn btn-line" disabled={!hasNext}
                            onClick={() => onPageChange(page + 1)}>Suivante</button>
                </nav>
            )}
            {target && (
                <ConfirmDialog title="Déverrouiller ce compte ?" confirmLabel="Déverrouiller" cancelLabel="Retour"
                               tone="primary" busy={busy} error={error} onConfirm={confirmUnlock}
                               onClose={() => { setTarget(null); setError(null); }}>
                    <p>{target.userFullName ?? target.userEmail ?? "Compte non renseigné"}</p>
                </ConfirmDialog>
            )}
        </>
    );
}
