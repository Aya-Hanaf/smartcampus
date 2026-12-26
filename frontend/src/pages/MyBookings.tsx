import { useCallback, useEffect, useState } from "react";
import { Link, useLocation, useSearchParams } from "react-router-dom";
import { cancelBooking, cancelSeries, checkIn, getCalendarFile, getMyBookings, type Booking } from "../api/bookings";
import { apiErrorMessage } from "../api/errors";
import ConfirmDialog from "../components/ConfirmDialog";
import {
    canChange, canCheckIn, CHECK_IN_AFTER, CHECK_IN_BEFORE, groupBySeries, pastBookings, seriesText, slotText,
    upcomingBookings, type BookingGroup,
} from "../utils/bookings";
import { dayText, relativeDayText, shiftedTimeText, timeText } from "../utils/dates";
import "./MyBookings.css";

type CancelTarget = { kind: "booking"; booking: Booking } | { kind: "series"; sessions: Booking[] };

const PAST_BADGES: Record<Booking["status"], { label: string; color: string }> = {
    CONFIRMED: { label: "Terminée", color: "" },
    PENDING: { label: "Sans réponse", color: "" },
    CANCELLED: { label: "Annulée", color: "badge-red" },
    RELEASED: { label: "Libérée", color: "" },
    REFUSED: { label: "Refusée", color: "badge-red" },
};

/** SC-38 : mes réservations, à venir et passées. */
export default function MyBookings() {
    const location = useLocation();
    const [searchParams, setSearchParams] = useSearchParams();
    const [bookings, setBookings] = useState<Booking[] | null>(null);
    const [now, setNow] = useState(() => Date.now());
    const [tab, setTab] = useState<"upcoming" | "past">("upcoming");
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>((location.state as { message?: string } | null)?.message ?? null);
    const [target, setTarget] = useState<CancelTarget | null>(null);
    const [cancelError, setCancelError] = useState<string | null>(null);

    // lien « annuler » de l'e-mail de confirmation : /my-bookings?cancel=12 (SC-45)
    const cancelId = searchParams.get("cancel");

    const load = useCallback(async () => {
        try {
            setBookings(await getMyBookings());
        } catch (err) {
            setError(apiErrorMessage(err));
        }
    }, []);

    useEffect(() => {
        let active = true;
        getMyBookings()
            .then((list) => {
                if (!active) return;
                setBookings(list);
                if (!cancelId) return;
                const booking = list.find((item) => String(item.id) === cancelId);
                if (booking && canChange(booking, Date.now())) setTarget({ kind: "booking", booking });
                else setError("Cette réservation ne peut plus être annulée.");
                setSearchParams({}, { replace: true });
            })
            .catch((err) => { if (active) setError(apiErrorMessage(err)); });
        return () => { active = false; };
        // chargement à l'ouverture de la page seulement ; le lien « annuler » n'est lu qu'une fois
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    // le bouton « Confirmer ma présence » apparaît tout seul à l'heure prévue
    useEffect(() => {
        const timer = window.setInterval(() => setNow(Date.now()), 20_000);
        return () => window.clearInterval(timer);
    }, []);

    function startAction() {
        setBusy(true);
        setError(null);
        setInfo(null);
    }

    async function confirmCancel() {
        if (!target) return;
        startAction();
        setCancelError(null);
        try {
            if (target.kind === "booking") await cancelBooking(target.booking.id);
            else await cancelSeries(target.sessions[0].seriesId ?? "");
            await load();
            setInfo(target.kind === "booking" ? "Réservation annulée." : "Série annulée.");
            setTarget(null);
        } catch (err) {
            setCancelError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    async function confirmPresence(booking: Booking) {
        startAction();
        try {
            await checkIn(booking.id);
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            await load();
            setNow(Date.now());
            setBusy(false);
        }
    }

    async function downloadCalendar() {
        startAction();
        try {
            const url = URL.createObjectURL(await getCalendarFile());
            const link = document.createElement("a");
            link.href = url;
            link.download = "smartcampus-reservations.ics";
            link.click();
            URL.revokeObjectURL(url);
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    function askCancel(next: CancelTarget) {
        setCancelError(null);
        setTarget(next);
    }

    const upcoming = upcomingBookings(bookings ?? [], now);
    const next = upcoming[0];
    // la prochaine réservation est affichée en grand ; une série garde sa carte, avec toutes ses séances
    const groups = groupBySeries(upcoming).filter((group) => group.sessions.length > 1 || group.sessions[0] !== next);
    const past = pastBookings(bookings ?? [], now);

    return (
        <main className="wrap bookings">
            {!next && <h1 className="title title-center">Mes réservations</h1>}
            {!bookings && !error && <p className="lead lead-center" role="status">Chargement de vos réservations…</p>}
            {bookings && !next && <p className="lead lead-center">Vous n’avez aucune réservation à venir.</p>}
            {next && (
                <section className="next-booking" aria-label="Prochaine réservation">
                    <p>{new Date(next.start).getTime() <= now ? "Votre réservation en cours" : "Votre prochaine réservation"}</p>
                    <h1 className="title">{relativeDayText(next.start, new Date(now))} à {timeText(next.start)}</h1>
                    <p className="lead">{next.roomName}, {next.buildingName}, jusqu’à {timeText(next.end)}</p>
                    {next.status === "PENDING" && <p className="alert alert-info">En attente de validation par l’administration.</p>}
                    {next.checkedInAt && <p className="alert-success done" role="status">Présence confirmée</p>}
                    {(canCheckIn(next, now) || canChange(next, now)) && (
                        <div className="row">
                            {canCheckIn(next, now) && (
                                <button type="button" className="btn" onClick={() => confirmPresence(next)} disabled={busy}>Confirmer ma présence</button>
                            )}
                            {canChange(next, now) && (
                                <>
                                    <Link to={`/bookings/${next.id}/edit`} className="btn btn-line">Modifier</Link>
                                    <button type="button" className="btn btn-danger" onClick={() => askCancel({ kind: "booking", booking: next })}>Annuler</button>
                                </>
                            )}
                        </div>
                    )}
                    {next.status === "CONFIRMED" && !next.checkedInAt && (
                        <p className="muted check-in-note">
                            Présence à confirmer entre {shiftedTimeText(next.start, -CHECK_IN_BEFORE)} et {shiftedTimeText(next.start, CHECK_IN_AFTER)}, sinon la salle est libérée.
                        </p>
                    )}
                </section>
            )}

            {error && <p className="alert alert-error" role="alert">{error}</p>}
            {info && <p className="alert alert-success" role="status">{info}</p>}

            {bookings && (
                <>
                    <div className="bookings-bar">
                        <div className="tabs" role="group" aria-label="Période">
                            <button type="button" className={`tab${tab === "upcoming" ? " active" : ""}`} aria-pressed={tab === "upcoming"} onClick={() => setTab("upcoming")}>À venir</button>
                            <button type="button" className={`tab${tab === "past" ? " active" : ""}`} aria-pressed={tab === "past"} onClick={() => setTab("past")}>Passées</button>
                        </div>
                        {upcoming.length > 0 && (
                            <button type="button" className="btn btn-line" onClick={downloadCalendar} disabled={busy}>Ajouter à mon agenda (.ics)</button>
                        )}
                    </div>
                    <section className="cards cards-wide" aria-label={tab === "upcoming" ? "Réservations à venir" : "Réservations passées"}>
                        {tab === "upcoming" && groups.map((group) => (
                            <UpcomingCard key={group.key} group={group} now={now} onCancel={askCancel} />
                        ))}
                        {tab === "past" && past.map((booking) => <PastCard key={booking.id} booking={booking} />)}
                        <Link to="/rooms" className="book-more">
                            {upcoming.length > 0 ? "Réserver une autre salle" : "Réserver une salle"}
                            <svg aria-hidden="true" width="40" height="40" viewBox="0 0 40 40" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
                                <path d="M6 20h28M22 8l12 12-12 12" />
                            </svg>
                        </Link>
                    </section>
                </>
            )}

            {target && (
                <ConfirmDialog title={target.kind === "booking" ? "Annuler cette réservation ?" : "Annuler toute la série ?"}
                               confirmLabel="Oui, annuler" cancelLabel="Garder" busy={busy} error={cancelError}
                               onConfirm={confirmCancel} onClose={() => setTarget(null)}>
                    <p>
                        {target.kind === "booking"
                            ? `${target.booking.roomName}, ${slotText(target.booking)}`
                            : `${target.sessions[0].roomName}, ${target.sessions.length} séances à venir`}
                    </p>
                </ConfirmDialog>
            )}
        </main>
    );
}

function UpcomingCard({ group, now, onCancel }: { group: BookingGroup; now: number; onCancel: (target: CancelTarget) => void }) {
    const { sessions } = group;
    const first = sessions[0];
    const isSeries = sessions.length > 1;
    // première séance qu'on peut encore modifier (celle en cours est déjà commencée)
    const editable = sessions.find((session) => canChange(session, now));

    return (
        <article className="card booking-card">
            <div className="booking-card-head">
                <div>
                    <p className="muted">{isSeries ? seriesText(sessions) : dayText(first.start)}</p>
                    <p className="big">{timeText(first.start)}</p>
                </div>
                <div className="row">
                    {isSeries && <span className="badge badge-blue">Série</span>}
                    {first.status === "PENDING" && <span className="badge badge-orange">En attente</span>}
                </div>
            </div>
            <div>
                <h2 className="subheading">{first.roomName}</h2>
                <p className="muted">{first.buildingName}, jusqu’à {timeText(first.end)}{isSeries && `, ${sessions.length} séances`}</p>
                {editable && (
                    <div className="row">
                        <Link to={`/bookings/${editable.id}/edit`} className="btn btn-line">{isSeries ? "Modifier la prochaine" : "Modifier"}</Link>
                        <button type="button" className="btn btn-danger" onClick={() => onCancel({ kind: "booking", booking: editable })}>
                            {isSeries ? "Annuler la prochaine" : "Annuler"}
                        </button>
                        {isSeries && (
                            <button type="button" className="btn btn-danger" onClick={() => onCancel({ kind: "series", sessions: sessions.filter((s) => canChange(s, now)) })}>
                                Annuler la série
                            </button>
                        )}
                    </div>
                )}
            </div>
        </article>
    );
}

function PastCard({ booking }: { booking: Booking }) {
    const badge = booking.checkedInAt ? { label: "Présence confirmée", color: "badge-green" } : PAST_BADGES[booking.status];
    return (
        <article className="card booking-card">
            <div className="booking-card-head">
                <div>
                    <p className="muted">{dayText(booking.start)}</p>
                    <p className="big">{timeText(booking.start)}</p>
                </div>
                <span className={`badge ${badge.color}`}>{badge.label}</span>
            </div>
            <div>
                <h2 className="subheading">{booking.roomName}</h2>
                <p className="muted">
                    {booking.status === "RELEASED"
                        ? "Présence non confirmée, la salle a été libérée."
                        : `${booking.buildingName}, jusqu’à ${timeText(booking.end)}`}
                </p>
            </div>
        </article>
    );
}
