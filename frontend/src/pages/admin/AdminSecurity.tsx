import { useCallback, useState } from "react";
import { getSecurityEvents } from "../../api/admin";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";

const LABELS: Record<string, string> = {
    LOGIN_FAILED_3_TIMES: "Compte verrouillé après échecs de connexion",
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
            <label className="field">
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
    const { result } = useApiData(fetchPage);
    const events = result.status === "ready" ? result.data.events : [];
    const hasNext = result.status === "ready" && result.data.hasNext;

    return (
        <>
            <ApiState result={result} />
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
                            <time className="muted" dateTime={event.at}>{formatTimestamp(event.at)}</time>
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
        </>
    );
}
