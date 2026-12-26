import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { getUser } from "../api/auth";
import { getMyBookings, rescheduleBooking, type Booking } from "../api/bookings";
import { apiErrorMessage } from "../api/errors";
import SlotPicker from "../components/SlotPicker";
import { rangeText, type SlotRange } from "../components/slots";
import { HOURS, useAvailability } from "../components/useAvailability";
import { canChange } from "../utils/bookings";
import { dateValue, dayText, localDateTime, timeText } from "../utils/dates";
import "./MyBookings.css";

/** SC-39 : déplacer une réservation, dans la même salle. */
export default function EditBooking() {
    const { bookingId } = useParams<"bookingId">();
    const [booking, setBooking] = useState<Booking | null>(null);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let active = true;
        getMyBookings()
            .then((list) => {
                if (!active) return;
                const found = list.find((item) => String(item.id) === bookingId);
                if (!found) setError("Réservation introuvable.");
                else if (!canChange(found, Date.now())) setError("Cette réservation ne peut plus être modifiée.");
                else setBooking(found);
            })
            .catch((err) => { if (active) setError(apiErrorMessage(err)); });
        return () => { active = false; };
    }, [bookingId]);

    return (
        <main className="wrap">
            <Link to="/bookings" className="back-link">Mes réservations</Link>
            {error && <p className="alert alert-error" role="alert">{error}</p>}
            {!error && !booking && <p className="muted" role="status">Chargement…</p>}
            {booking && <EditForm booking={booking} />}
        </main>
    );
}

function EditForm({ booking }: { booking: Booking }) {
    const navigate = useNavigate();
    const bookedDate = booking.start.slice(0, 10);
    const [date, setDate] = useState(bookedDate);
    const [today] = useState(() => dateValue(new Date()));
    const [range, setRange] = useState<SlotRange | null>(null);
    const [saving, setSaving] = useState(false);
    const [saveError, setSaveError] = useState<string | null>(null);
    const { freeRooms, loading, closed, error, refresh } = useAvailability(date);

    // le créneau actuel compte comme libre : on peut le raccourcir ou le décaler d'une heure
    const isFree = (hour: number) => {
        const start = localDateTime(date, hour);
        const mine = start >= booking.start && start < booking.end;
        return freeRooms?.has(hour) === true && (mine || freeRooms.get(hour)!.has(booking.roomId));
    };

    async function save() {
        if (!range) return;
        setSaving(true);
        setSaveError(null);
        try {
            await rescheduleBooking(booking.id, localDateTime(date, range.start), localDateTime(date, range.end));
            navigate("/bookings", { state: { message: `Réservation déplacée : ${rangeText(date, range)}.` } });
        } catch (err) {
            setSaveError(apiErrorMessage(err, { 409: "Ce créneau vient d’être pris. Choisissez-en un autre." }));
            setSaving(false);
            refresh();
        }
    }

    return (
        <div className="split">
            <div>
                <h1 className="title">Changer de créneau</h1>
                <p className="muted" style={{ marginTop: 36 }}>Créneau actuel</p>
                <p className="current-slot">{dayText(booking.start)}<br />{timeText(booking.start)} à {timeText(booking.end)}</p>
                <p className="muted" style={{ marginTop: 28 }}>
                    Vous gardez {booking.roomName}. Pour une autre salle, annulez cette réservation puis réservez à nouveau.
                </p>
            </div>
            <section className="card stack" aria-label="Nouveau créneau">
                <h2 className="heading">Nouveau créneau</h2>
                <label className="field">Date
                    <input className="input" type="date" min={today} value={date} onChange={(event) => {
                        setDate(event.target.value);
                        setRange(null);
                        setSaveError(null);
                    }} />
                </label>
                {error && <p className="alert alert-error" role="alert">{error}</p>}
                {closed && <p className="alert alert-info">Choisissez un jour du lundi au samedi.</p>}
                {loading && <p className="muted" role="status">Recherche des créneaux libres…</p>}
                {!closed && freeRooms && (
                    <SlotPicker label={`Créneaux de ${booking.roomName}`} hours={HOURS} isFree={isFree} value={range}
                                onChange={(next) => { setRange(next); setSaveError(null); }}
                                maxHours={getUser()?.role === "STUDENT" ? 3 : HOURS.length} />
                )}
                <p className="muted" aria-live="polite">{range ? rangeText(date, range) : "Choisissez une heure, puis une autre pour prolonger."}</p>
                {saveError && <p className="alert alert-error" role="alert">{saveError}</p>}
                <div className="row">
                    <button type="button" className="btn" onClick={save} disabled={!range || saving}>{saving ? "Enregistrement…" : "Enregistrer"}</button>
                    <Link to="/bookings" className="btn btn-line">Ne rien changer</Link>
                </div>
            </section>
        </div>
    );
}
