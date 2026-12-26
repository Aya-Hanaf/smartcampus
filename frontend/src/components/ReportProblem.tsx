import { useState } from "react";
import { apiErrorMessage, isMissingEndpoint } from "../api/errors";
import { reportProblem } from "../api/roomExtras";
import type { Room } from "../api/rooms";
import ConfirmDialog from "./ConfirmDialog";

/** SC-60 : bouton « Signaler un problème » de la fiche d'une salle. */
export default function ReportProblem({ room, onReported }: { room: Room; onReported: () => Promise<void> }) {
    const [open, setOpen] = useState(false);
    const [description, setDescription] = useState("");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [sent, setSent] = useState(false);

    async function send() {
        if (!description.trim()) {
            setError("Décrivez le problème en quelques mots.");
            return;
        }
        setBusy(true);
        setError(null);
        try {
            await reportProblem(room.id, description.trim());
            setOpen(false);
            setDescription("");
            setSent(true);
            await onReported();
        } catch (err) {
            setError(isMissingEndpoint(err) ? "Le signalement n’est pas encore disponible sur le serveur." : apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    return (
        <>
            <button type="button" className="btn btn-line" onClick={() => { setOpen(true); setSent(false); setError(null); }}>Signaler un problème</button>
            {sent && <p className="alert alert-success" role="status">Merci, le problème est signalé à l’administration.</p>}
            {open && (
                <ConfirmDialog title="Signaler un problème" confirmLabel="Envoyer" cancelLabel="Fermer" tone="primary" busy={busy} error={error}
                               onConfirm={send} onClose={() => setOpen(false)}>
                    <label className="field" style={{ marginTop: 18 }}>Que se passe-t-il dans {room.name} ?
                        <textarea className="input" maxLength={500} placeholder="Le projecteur ne s’allume pas" value={description}
                                  onChange={(event) => setDescription(event.target.value)} />
                    </label>
                </ConfirmDialog>
            )}
        </>
    );
}
