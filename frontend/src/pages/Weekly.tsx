import { useEffect, useState, type FormEvent } from "react";
import { Link, Navigate } from "react-router-dom";
import { getUser } from "../api/auth";
import { createSeries, previewSeries, type Occurrence, type RecurringRequest } from "../api/bookings";
import { apiErrorMessage } from "../api/errors";
import { getRooms, type Room } from "../api/rooms";
import { HOURS } from "../components/useAvailability";
import { dateValue, hourText, nextOpenDay, shortDayText } from "../utils/dates";
import "./Weekly.css";

function weeksLater(date: string, weeks: number): string {
    const day = new Date(`${date}T12:00:00`);
    day.setDate(day.getDate() + weeks * 7);
    return dateValue(day);
}

/** SC-40 : même créneau chaque semaine, réservé aux enseignants (et à l'administration). */
export default function Weekly() {
    const [rooms, setRooms] = useState<Room[]>([]);
    const [roomId, setRoomId] = useState("");
    const [firstDate, setFirstDate] = useState(() => weeksLater(nextOpenDay(), 1));
    const [untilDate, setUntilDate] = useState(() => weeksLater(nextOpenDay(), 9));
    const [from, setFrom] = useState(10);
    const [to, setTo] = useState(12);
    const [preview, setPreview] = useState<{ request: RecurringRequest; weeks: Occurrence[] } | null>(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [created, setCreated] = useState<string | null>(null);

    useEffect(() => {
        let active = true;
        getRooms()
            .then((list) => {
                if (!active) return;
                setRooms(list);
                setRoomId((current) => current || String(list[0]?.id ?? ""));
            })
            .catch((err) => { if (active) setError(apiErrorMessage(err)); });
        return () => { active = false; };
    }, []);

    if (getUser()?.role === "STUDENT") return <Navigate to="/rooms" replace />;

    /** Un aperçu ne vaut que pour les valeurs vérifiées. */
    function change(update: () => void) {
        update();
        setPreview(null);
        setCreated(null);
        setError(null);
    }

    async function check(event: FormEvent) {
        event.preventDefault();
        setLoading(true);
        setError(null);
        setCreated(null);
        const request = { roomId: Number(roomId), firstDate, untilDate, startTime: hourText(from), endTime: hourText(to) };
        try {
            setPreview({ request, weeks: await previewSeries(request) });
        } catch (err) {
            setPreview(null);
            setError(apiErrorMessage(err));
        } finally {
            setLoading(false);
        }
    }

    async function create() {
        if (!preview) return;
        setLoading(true);
        setError(null);
        try {
            const result = await createSeries(preview.request);
            const count = result.created.length;
            setPreview(null);
            setCreated(result.created[0]?.status === "PENDING"
                ? `Demande envoyée à l’administration pour ${count} séance${count > 1 ? "s" : ""}.`
                : `Série créée : ${count} séance${count > 1 ? "s" : ""}.`);
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setLoading(false);
        }
    }

    const free = preview?.weeks.filter((week) => week.available).length ?? 0;
    const taken = (preview?.weeks.length ?? 0) - free;

    return (
        <main className="wrap">
            <h1 className="title title-center">Chaque semaine, la même salle</h1>
            <p className="lead lead-center">Réservé aux enseignants, jusqu’à 20 semaines.</p>
            <div className="weekly">
                <form className="card stack" aria-label="Série" onSubmit={check}>
                    <h2 className="heading">Votre série</h2>
                    <label className="field">Salle
                        <select className="input" value={roomId} required onChange={(event) => change(() => setRoomId(event.target.value))}>
                            {rooms.map((room) => <option key={room.id} value={room.id}>{room.name}, {room.buildingName}</option>)}
                        </select>
                    </label>
                    <div className="two-columns">
                        <label className="field">Première semaine
                            <input className="input" type="date" required value={firstDate} onChange={(event) => change(() => setFirstDate(event.target.value))} />
                        </label>
                        <label className="field">Dernière semaine
                            <input className="input" type="date" required min={firstDate} value={untilDate} onChange={(event) => change(() => setUntilDate(event.target.value))} />
                        </label>
                    </div>
                    <div className="two-columns">
                        <label className="field">De
                            <select className="input" value={from} onChange={(event) => change(() => {
                                const hour = Number(event.target.value);
                                setFrom(hour);
                                if (to <= hour) setTo(hour + 1);
                            })}>
                                {HOURS.map((hour) => <option key={hour} value={hour}>{hourText(hour)}</option>)}
                            </select>
                        </label>
                        <label className="field">À
                            <select className="input" value={to} onChange={(event) => change(() => {
                                const hour = Number(event.target.value);
                                setTo(hour);
                                if (from >= hour) setFrom(hour - 1);
                            })}>
                                {HOURS.map((hour) => <option key={hour} value={hour + 1}>{hourText(hour + 1)}</option>)}
                            </select>
                        </label>
                    </div>
                    <button type="submit" className="btn btn-line" disabled={loading || !roomId}>Vérifier les semaines</button>
                    {error && <p className="alert alert-error" role="alert">{error}</p>}
                </form>

                <section className="card" aria-label="Aperçu" aria-live="polite">
                    {created ? (
                        <div className="stack">
                            <p className="alert alert-success">{created}</p>
                            <Link to="/bookings" className="btn">Voir mes réservations</Link>
                        </div>
                    ) : preview ? (
                        <>
                            <div className="weekly-head">
                                <div>
                                    <p className="big">{free} séance{free > 1 ? "s" : ""}</p>
                                    <p className="muted">
                                        {taken === 0 ? "Toutes les semaines sont libres."
                                            : taken === 1 ? "La semaine non disponible sera ignorée."
                                                : `Les ${taken} semaines non disponibles seront ignorées.`}
                                    </p>
                                </div>
                                <button type="button" className="btn" onClick={create} disabled={loading || free === 0}>Créer la série</button>
                            </div>
                            <div className="weeks">
                                {preview.weeks.map((week) => (
                                    <div key={week.date} className={`week${week.available ? "" : " taken"}`}>
                                        <p>{shortDayText(week.date)}</p>
                                        <p>{week.available ? "Libre" : week.reason?.includes("fermée") ? "Salle fermée" : "Déjà réservée"}</p>
                                    </div>
                                ))}
                            </div>
                        </>
                    ) : (
                        <p className="muted">Vérifiez les semaines pour voir celles qui sont libres avant de créer la série.</p>
                    )}
                </section>
            </div>
        </main>
    );
}
