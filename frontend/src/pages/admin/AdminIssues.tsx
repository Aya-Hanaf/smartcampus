import { useCallback, useState } from "react";
import { Link } from "react-router-dom";
import { getAdminIssues, updateIssueStatus } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import { ISSUE_STATUS_LABELS, type IssueStatus } from "../../api/roomExtras";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";
import { dayText, timeText } from "../../utils/dates";

const STATUSES: IssueStatus[] = ["OPEN", "IN_PROGRESS", "RESOLVED"];

export default function AdminIssues() {
    const [page, setPage] = useState(0);
    return <IssuesPage key={page} page={page} onPageChange={setPage} />;
}

function IssuesPage({ page, onPageChange }: { page: number; onPageChange: (page: number) => void }) {
    const fetchPage = useCallback(() => getAdminIssues(page), [page]);
    const { result, reload } = useApiData(fetchPage);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [message, setMessage] = useState<string | null>(null);

    async function changeStatus(id: number, status: IssueStatus) {
        setBusy(true);
        setError(null);
        setMessage(null);
        try {
            await updateIssueStatus(id, status);
            setMessage("Statut mis à jour.");
            await reload();
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    const issues = result.status === "ready" ? result.data.issues : [];
    const hasNext = result.status === "ready" && result.data.hasNext;

    return (
        <>
            <h1 className="title title-center">Signalements</h1>
            <ApiState result={result} />
            {error && <p className="alert alert-error" role="alert">{error}</p>}
            {message && <p className="alert alert-success" role="status">{message}</p>}
            {result.status === "ready" && issues.length === 0 && <p>Aucun signalement sur cette page.</p>}
            <section className="cards" aria-label="Signalements">
                {issues.map(({ issue, roomId, roomName, buildingName, authorName, authorEmail }) => (
                    <article className="card admin-card" key={issue.id}>
                        <div>
                            <h2 className="subheading"><Link to={`/rooms/${roomId}`}>{roomName}</Link></h2>
                            <p className="muted">{buildingName} · {authorName} ({authorEmail})</p>
                            <time dateTime={issue.createdAt}>{dayText(issue.createdAt)} à {timeText(issue.createdAt)}</time>
                            <p style={{ overflowWrap: "anywhere" }}>{issue.description}</p>
                        </div>
                        <label className="field">Statut du signalement #{issue.id}
                            <select className="input" value={issue.status} disabled={busy}
                                    onChange={(event) => void changeStatus(issue.id, event.target.value as IssueStatus)}>
                                {STATUSES.map((status) => (
                                    <option key={status} value={status}>{ISSUE_STATUS_LABELS[status]}</option>
                                ))}
                            </select>
                        </label>
                    </article>
                ))}
            </section>
            {(page > 0 || hasNext) && (
                <nav className="row" aria-label="Pages des signalements">
                    <button type="button" className="btn btn-line" disabled={busy || page === 0}
                            onClick={() => onPageChange(page - 1)}>Précédente</button>
                    <span>Page {page + 1}</span>
                    <button type="button" className="btn btn-line" disabled={busy || !hasNext}
                            onClick={() => onPageChange(page + 1)}>Suivante</button>
                </nav>
            )}
        </>
    );
}
