import { useState } from "react";
import { Link } from "react-router-dom";
import { createBooking } from "../api/bookings";
import { apiErrorMessage } from "../api/errors";
import { getUser } from "../api/auth";
import type { Room } from "../api/rooms";
import { localDateTime } from "../utils/dates";
import SlotPicker from "./SlotPicker";
import { rangeText, type SlotRange } from "./slots";
import type { FreeRooms } from "./useAvailability";

const STUDENT_MAX_HOURS = 3;
const DAY_HOURS = 11;

interface BookingPanelProps {
    room: Room;
    date: string;
    hours: number[];
    freeRooms: FreeRooms;
    /** Appelé après une réservation ou un refus, pour relire les disponibilités. */
    onChanged: () => void;
}

/** Créneaux d'une salle, puis confirmation de la réservation. */
export default function BookingPanel({ room, date, hours, freeRooms, onChanged }: BookingPanelProps) {
    const [range, setRange] = useState<SlotRange | null>(null);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [done, setDone] = useState<string | null>(null);

    const role = getUser()?.role;
    const maxHours = role === "STUDENT" ? STUDENT_MAX_HOURS : DAY_HOURS;
    const isFree = (hour: number) => freeRooms.get(hour)?.has(room.id) ?? false;

    if (role === "STUDENT" && room.type !== "WORK") {
        return <p className="alert alert-info">Les étudiants peuvent réserver uniquement les salles de travail.</p>;
    }

    function choose(next: SlotRange | null) {
        setRange(next);
        setError(null);
        setDone(null);
    }

    async function confirm() {
        if (!range) return;
        setSaving(true);
        setError(null);
        try {
            const booking = await createBooking(room.id, localDateTime(date, range.start), localDateTime(date, range.end));
            const slot = rangeText(date, range);
            setDone(booking.status === "PENDING"
                ? `Demande envoyée à l’administration : ${slot}.`
                : `C’est réservé : ${slot}.`);
            setRange(null);
        } catch (err) {
            setError(apiErrorMessage(err, { 409: "Ce créneau vient d’être pris. Choisissez-en un autre." }));
        } finally {
            setSaving(false);
            onChanged();
        }
    }

    return (
        <>
            <SlotPicker label={`Créneaux de ${room.name}`} hours={hours} isFree={isFree} value={range}
                        onChange={choose} maxHours={maxHours} />
            {range && (
                <div className="confirm-booking" role="group" aria-label="Confirmer la réservation">
                    <p aria-live="polite">{rangeText(date, range)}</p>
                    <div className="row">
                        <button type="button" className="btn" onClick={confirm} disabled={saving}>
                            {saving ? "Réservation…" : "Réserver"}
                        </button>
                        <button type="button" className="btn-text" onClick={() => choose(null)} disabled={saving}>Effacer</button>
                    </div>
                </div>
            )}
            {error && <p className="alert alert-error" role="alert">{error}</p>}
            {done && (
                <p className="alert alert-success" role="status">
                    {done}
                    {" "}<Link to="/bookings">Voir mes réservations</Link>
                </p>
            )}
        </>
    );
}
