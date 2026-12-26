import { useState } from "react";
import { approveRequest, getAmphitheaterRequests, refuseRequest, type AmphitheaterRequest } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import ApiState from "../../components/ApiState";
import ConfirmDialog from "../../components/ConfirmDialog";
import { useApiData } from "../../components/useApiData";
import { dayText, timeText } from "../../utils/dates";

/** SC-43 : demandes d'amphithéâtre à valider. */
export default function AdminRequests() {
    const { result, reload } = useApiData(getAmphitheaterRequests);
    const [refusing, setRefusing] = useState<AmphitheaterRequest | null>(null);
    const [reason, setReason] = useState("");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>(null);

    async function decide(action: () => Promise<void>, message: string) {
        setBusy(true);
        setError(null);
        setInfo(null);
        try {
            await action();
            setInfo(message);
            setRefusing(null);
            await reload();
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    const requests = result.status === "ready" ? result.data : [];
    const title = result.status !== "ready" ? "Demandes d’amphi"
        : requests.length === 0 ? "Tout est traité"
            : requests.length === 1 ? "Une demande à traiter" : `${requests.length} demandes à traiter`;

    return (
        <>
            <h1 className="title title-center">{title}</h1>
            {requests.length > 0 && <p className="lead lead-center">Le créneau reste bloqué tant que vous n’avez pas répondu.</p>}
            {info && <p className="alert alert-success" role="status">{info}</p>}
            {error && !refusing && <p className="alert alert-error" role="alert">{error}</p>}
            <ApiState result={result} />
            <section className="cards cards-wide" aria-label="Demandes">
                {requests.map((request) => (
                    <article className="card admin-card" key={request.id}>
                        <div>
                            <p className="muted">{dayText(request.start)}</p>
                            <p className="big">{timeText(request.start)} à {timeText(request.end)}</p>
                        </div>
                        <div>
                            <h2 className="subheading">{request.roomName}</h2>
                            <p className="muted">{request.requesterName}<br />{request.requesterEmail}</p>
                        </div>
                        <div className="row">
                            <button type="button" className="btn" disabled={busy} onClick={() => decide(() => approveRequest(request.id), "Demande approuvée.")}>Approuver</button>
                            <button type="button" className="btn btn-danger" disabled={busy} onClick={() => { setReason(""); setError(null); setRefusing(request); }}>Refuser</button>
                        </div>
                    </article>
                ))}
            </section>
            {refusing && (
                <ConfirmDialog title="Refuser cette demande ?" confirmLabel="Refuser" cancelLabel="Retour" busy={busy} error={error}
                               onConfirm={() => decide(() => refuseRequest(refusing.id, reason.trim()), "Demande refusée.")}
                               onClose={() => { setRefusing(null); setError(null); }}>
                    <p>{refusing.roomName}, {dayText(refusing.start)}, demandé par {refusing.requesterName}.</p>
                    <label className="field" style={{ marginTop: 18 }}>Motif, envoyé à l’enseignant
                        <textarea className="input" maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} />
                    </label>
                </ConfirmDialog>
            )}
        </>
    );
}
