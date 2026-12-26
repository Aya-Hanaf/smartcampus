import { useState, type FormEvent } from "react";
import { createClosure, deleteClosure, getAdminRooms, getClosures, type AdminRoom, type Closure } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import ApiState from "../../components/ApiState";
import ConfirmDialog from "../../components/ConfirmDialog";
import { useApiData } from "../../components/useApiData";
import { CLOSING_HOUR, dateValue, dayText, hourText, localDateTime, nextOpenDay, OPENING_HOUR, timeText } from "../../utils/dates";

const HOURS = Array.from({ length: CLOSING_HOUR - OPENING_HOUR + 1 }, (_, index) => OPENING_HOUR + index);

/** "Lundi 28 décembre, 08:00 à 19:00" ou "Lundi 28 décembre, 08:00 au mercredi 30 décembre, 19:00" */
function periodText({ start, end }: Pick<Closure, "start" | "end">): string {
    const begin = `${dayText(start)}, ${timeText(start)}`;
    return start.slice(0, 10) === end.slice(0, 10)
        ? `${begin} à ${timeText(end)}`
        : `${begin} au ${dayText(end).toLowerCase()}, ${timeText(end)}`;
}

/** SC-58 : fermer une salle ou tout le campus pendant une période. */
export default function AdminClosures() {
    const { result, reload } = useApiData(getClosures);
    const { result: roomsResult } = useApiData(getAdminRooms);
    const [now, setNow] = useState(() => Date.now());
    const [tab, setTab] = useState<"upcoming" | "past">("upcoming");
    const [target, setTarget] = useState<Closure | null>(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>(null);

    const rooms = roomsResult.status === "ready" ? roomsResult.data : [];
    const placeName = (roomId: number | null) =>
        roomId === null ? "Tout le campus" : rooms.find((room) => room.id === roomId)?.name ?? "Salle";

    async function refresh(message: string) {
        await reload();
        setNow(Date.now());
        setInfo(message);
    }

    async function confirmDelete() {
        if (!target) return;
        setBusy(true);
        setError(null);
        try {
            await deleteClosure(target.id);
            setTarget(null);
            await refresh("Fermeture supprimée. Le créneau peut de nouveau être réservé.");
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    const closures = result.status === "ready" ? result.data : [];
    const isOver = (closure: Closure) => new Date(closure.end).getTime() <= now;
    const shown = tab === "past"
        ? closures.filter(isOver)
        : closures.filter((closure) => !isOver(closure)).sort((a, b) => a.start.localeCompare(b.start));

    return (
        <>
            <h1 className="title title-center">Fermetures</h1>
            <p className="lead lead-center">Jour férié, travaux, événement : personne ne peut réserver pendant une fermeture.</p>
            <ApiState result={roomsResult} />
            {roomsResult.status === "ready" && (
                <ClosureForm rooms={rooms.filter((room) => room.active)} placeName={placeName}
                             onStart={() => setInfo(null)} onCreated={refresh} />
            )}
            {info && <p className="alert alert-success" role="status">{info}</p>}
            <ApiState result={result} />
            {result.status === "ready" && (
                <>
                    <div className="admin-tabs closure-tabs">
                        <div className="tabs" role="group" aria-label="Période">
                            <button type="button" className={`tab${tab === "upcoming" ? " active" : ""}`} aria-pressed={tab === "upcoming"} onClick={() => setTab("upcoming")}>À venir</button>
                            <button type="button" className={`tab${tab === "past" ? " active" : ""}`} aria-pressed={tab === "past"} onClick={() => setTab("past")}>Passées</button>
                        </div>
                    </div>
                    {shown.length === 0 && (
                        <div className="card state"><p className="muted">{tab === "past" ? "Aucune fermeture passée." : "Aucune fermeture prévue."}</p></div>
                    )}
                    <section className="cards" aria-label={tab === "past" ? "Fermetures passées" : "Fermetures à venir"}>
                        {shown.map((closure) => (
                            <article className="card admin-card" key={closure.id}>
                                <div>
                                    {!isOver(closure) && new Date(closure.start).getTime() <= now && <span className="badge badge-orange">En cours</span>}
                                    <h2 className="subheading closure-place">{placeName(closure.roomId)}</h2>
                                    <p className="muted">{periodText(closure)}</p>
                                    <p className="closure-reason">{closure.reason}</p>
                                </div>
                                {!isOver(closure) && (
                                    <div className="row">
                                        <button type="button" className="btn btn-danger" disabled={busy}
                                                aria-label={`Supprimer la fermeture : ${closure.reason}`}
                                                onClick={() => { setError(null); setInfo(null); setTarget(closure); }}>Supprimer</button>
                                    </div>
                                )}
                            </article>
                        ))}
                    </section>
                </>
            )}
            {target && (
                <ConfirmDialog title="Supprimer cette fermeture ?" confirmLabel="Oui, supprimer" cancelLabel="Garder"
                               busy={busy} error={error} onConfirm={confirmDelete}
                               onClose={() => { setTarget(null); setError(null); }}>
                    <p>{placeName(target.roomId)}. {periodText(target)}.</p>
                    <p>Les réservations déjà annulées ne reviendront pas.</p>
                </ConfirmDialog>
            )}
        </>
    );
}

interface ClosureFormProps {
    rooms: AdminRoom[];
    placeName: (roomId: number | null) => string;
    onStart: () => void;
    onCreated: (message: string) => Promise<void>;
}

function ClosureForm({ rooms, placeName, onStart, onCreated }: ClosureFormProps) {
    const [roomId, setRoomId] = useState("");
    const [startDate, setStartDate] = useState(() => nextOpenDay());
    const [endDate, setEndDate] = useState(() => nextOpenDay());
    const [today] = useState(() => dateValue(new Date()));
    const [from, setFrom] = useState(OPENING_HOUR);
    const [to, setTo] = useState(CLOSING_HOUR);
    const [reason, setReason] = useState("");
    const [pending, setPending] = useState<Omit<Closure, "id"> | null>(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);

    function check(event: FormEvent) {
        event.preventDefault();
        onStart();
        setError(null);
        if (!startDate || !endDate || !reason.trim()) {
            setError("Indiquez les dates et le motif.");
            return;
        }
        const closure = {
            roomId: roomId ? Number(roomId) : null,
            start: localDateTime(startDate, from),
            end: localDateTime(endDate, to),
            reason: reason.trim(),
        };
        if (closure.end <= closure.start) {
            setError("La fin doit être après le début.");
            return;
        }
        setPending(closure);
    }

    async function create() {
        if (!pending) return;
        setBusy(true);
        setError(null);
        try {
            const count = await createClosure(pending);
            setPending(null);
            setReason("");
            await onCreated(count === 0 ? "Fermeture enregistrée. Aucune réservation à annuler."
                : count === 1 ? "Fermeture enregistrée. 1 réservation a été annulée et son auteur est prévenu."
                    : `Fermeture enregistrée. ${count} réservations ont été annulées et leurs auteurs sont prévenus.`);
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    return (
        <form className="card stack closure-form" aria-label="Nouvelle fermeture" onSubmit={check} noValidate>
            <h2 className="heading">Nouvelle fermeture</h2>
            <label className="field">Lieu
                <select className="input" value={roomId} onChange={(event) => setRoomId(event.target.value)}>
                    <option value="">Tout le campus</option>
                    {rooms.map((room) => <option key={room.id} value={room.id}>{room.name}, {room.buildingName}</option>)}
                </select>
            </label>
            <div className="closure-dates">
                <label className="field">Du
                    <input className="input" type="date" min={today} value={startDate} onChange={(event) => {
                        setStartDate(event.target.value);
                        if (endDate < event.target.value) setEndDate(event.target.value);
                    }} />
                </label>
                <label className="field">À partir de
                    <select className="input" value={from} onChange={(event) => setFrom(Number(event.target.value))}>
                        {HOURS.slice(0, -1).map((hour) => <option key={hour} value={hour}>{hourText(hour)}</option>)}
                    </select>
                </label>
                <label className="field">Au
                    <input className="input" type="date" min={startDate || today} value={endDate} onChange={(event) => setEndDate(event.target.value)} />
                </label>
                <label className="field">Jusqu’à
                    <select className="input" value={to} onChange={(event) => setTo(Number(event.target.value))}>
                        {HOURS.slice(1).map((hour) => <option key={hour} value={hour}>{hourText(hour)}</option>)}
                    </select>
                </label>
            </div>
            <label className="field">Motif, envoyé aux personnes concernées
                <input className="input" type="text" maxLength={255} value={reason} onChange={(event) => setReason(event.target.value)} />
            </label>
            {!pending && error && <p className="alert alert-error" role="alert">{error}</p>}
            <button type="submit" className="btn">Fermer</button>
            {pending && (
                <ConfirmDialog title={`Fermer ${pending.roomId === null ? "tout le campus" : placeName(pending.roomId)} ?`}
                               confirmLabel="Oui, fermer" cancelLabel="Retour" busy={busy} error={error}
                               onConfirm={create} onClose={() => { setPending(null); setError(null); }}>
                    <p>{periodText(pending)}.</p>
                    <p>Les réservations prévues pendant cette période seront annulées et leurs auteurs prévenus.</p>
                </ConfirmDialog>
            )}
        </form>
    );
}
