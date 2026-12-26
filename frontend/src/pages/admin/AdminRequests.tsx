import { isAxiosError } from "axios";
import { useCallback, useState } from "react";
import { decideAmphitheaterRequest, getAmphitheaterRequests, type AmphitheaterRequest } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import ApiState from "../../components/ApiState";
import ConfirmDialog from "../../components/ConfirmDialog";
import { useApiData } from "../../components/useApiData";
import { dayText, timeText } from "../../utils/dates";

type Decision = Parameters<typeof decideAmphitheaterRequest>[1];

export default function AdminRequests() {
    const [page, setPage] = useState(0);
    return <RequestsPage key={page} page={page} onPageChange={setPage} />;
}

function RequestsPage({ page, onPageChange }: { page: number; onPageChange: (page: number) => void }) {
    const fetchPage = useCallback(() => getAmphitheaterRequests(page), [page]);
    const { result, reload } = useApiData(fetchPage);
    const [refusing, setRefusing] = useState<AmphitheaterRequest | null>(null);
    const [reason, setReason] = useState("");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>(null);

    async function decide(request: AmphitheaterRequest, decision: Decision) {
        setBusy(true);
        setError(null);
        setInfo(null);
        try {
            await decideAmphitheaterRequest(request, decision);
            setInfo(decision.decision === "APPROVE" ? "Demande approuvée." : "Demande refusée.");
            setRefusing(null);
            await reload();
        } catch (err) {
            if (isAxiosError(err) && err.response?.status === 409) {
                setRefusing(null);
                setError("Cette demande a changé ou a déjà été traitée. La liste a été actualisée.");
                await reload();
            } else {
                setError(apiErrorMessage(err));
            }
        } finally {
            setBusy(false);
        }
    }

    async function confirmRefusal() {
        if (!refusing) return;
        const trimmedReason = reason.trim();
        if (!trimmedReason) {
            setError("Indiquez un motif de refus.");
            return;
        }
        await decide(refusing, { decision: "REFUSE", reason: trimmedReason });
    }

    const requests = result.status === "ready" ? result.data.bookings : [];
    const hasNext = result.status === "ready" && result.data.hasNext;

    return (
        <>
            <h1 className="title title-center">Demandes d’amphi</h1>
            {requests.length > 0 && (
                <p className="lead lead-center">Le créneau reste bloqué tant que vous n’avez pas répondu.</p>
            )}
            {info && <p className="alert alert-success" role="status">{info}</p>}
            {error && !refusing && <p className="alert alert-error" role="alert">{error}</p>}
            <ApiState result={result} />
            {result.status === "ready" && requests.length === 0 && (
                <p className="muted">{page === 0 ? "Aucune demande en attente." : "Aucune demande sur cette page."}</p>
            )}
            <section className="cards cards-wide" aria-label="Demandes">
                {requests.map((request) => {
                    const { booking, requesterName } = request;
                    return (
                        <article className="card admin-card" key={booking.id}>
                            <div>
                                <p className="muted">{dayText(booking.start)}</p>
                                <p className="big">{timeText(booking.start)} à {timeText(booking.end)}</p>
                            </div>
                            <div>
                                <h2 className="subheading">{booking.roomName}</h2>
                                <p className="muted">{booking.buildingName}<br />{requesterName}</p>
                            </div>
                            <div className="row">
                                <button type="button" className="btn" disabled={busy}
                                        onClick={() => void decide(request, { decision: "APPROVE" })}>
                                    Approuver
                                </button>
                                <button type="button" className="btn btn-danger" disabled={busy}
                                        onClick={() => { setReason(""); setError(null); setRefusing(request); }}>
                                    Refuser
                                </button>
                            </div>
                        </article>
                    );
                })}
            </section>
            {(page > 0 || hasNext) && (
                <nav className="row" aria-label="Pages des demandes">
                    <button type="button" className="btn btn-line" disabled={busy || page === 0}
                            onClick={() => onPageChange(page - 1)}>Précédente</button>
                    <span>Page {page + 1}</span>
                    <button type="button" className="btn btn-line" disabled={busy || !hasNext}
                            onClick={() => onPageChange(page + 1)}>Suivante</button>
                </nav>
            )}
            {refusing && (
                <ConfirmDialog title="Refuser cette demande ?" confirmLabel="Refuser" cancelLabel="Retour"
                               busy={busy} error={error} onConfirm={confirmRefusal}
                               onClose={() => { setRefusing(null); setError(null); }}>
                    <p>{refusing.booking.roomName}, {dayText(refusing.booking.start)}, demandé par {refusing.requesterName}.</p>
                    <label className="field" style={{ marginTop: 18 }}>
                        Motif du refus (obligatoire, communiqué au demandeur)
                        <textarea className="input" maxLength={500} value={reason}
                                  onChange={(event) => setReason(event.target.value)} />
                    </label>
                </ConfirmDialog>
            )}
        </>
    );
}
