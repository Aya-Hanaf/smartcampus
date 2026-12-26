import { useCallback, useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { apiErrorMessage } from "../api/errors";
import { getRoomIssues, ISSUE_STATUS_LABELS } from "../api/roomExtras";
import { floorText, getRoom, ROOM_TYPE_LABELS, type Room } from "../api/rooms";
import BookingPanel from "../components/BookingPanel";
import ApiState from "../components/ApiState";
import FavoriteButton from "../components/FavoriteButton";
import ReportProblem from "../components/ReportProblem";
import { useFavorites } from "../components/useFavorites";
import { useApiData } from "../components/useApiData";
import RoomWeeklySchedule from "../components/RoomWeeklySchedule";
import { HOURS, useAvailability } from "../components/useAvailability";
import { dateValue, dayText, nextOpenDay } from "../utils/dates";
import "./Rooms.css";

type DetailsState =
    | { status: "loading" }
    | { status: "success"; room: Room }
    | { status: "error"; message: string };

/** SC-35 : fiche d'une salle, avec la réservation. */
export default function RoomDetails() {
    const { roomId } = useParams<"roomId">();
    return roomId ? <RoomDetailsContent key={roomId} roomId={roomId} /> : null;
}

function RoomDetailsContent({ roomId }: { roomId: string }) {
    const [details, setDetails] = useState<DetailsState>({ status: "loading" });

    useEffect(() => {
        const controller = new AbortController();
        const { signal } = controller;
        async function loadRoom() {
            try {
                const room = await getRoom(roomId, signal);
                if (!signal.aborted) setDetails({ status: "success", room });
            } catch (error) {
                if (!signal.aborted) {
                    setDetails({ status: "error", message: apiErrorMessage(error, { 404: "Salle introuvable." }) });
                }
            }
        }
        void loadRoom();
        return () => controller.abort();
    }, [roomId]);

    return (
        <main className="wrap">
            <Link to="/rooms" className="back-link">Toutes les salles</Link>
            {details.status === "loading" && <p role="status" className="muted">Chargement de la fiche…</p>}
            {details.status === "error" && <p className="alert alert-error" role="alert">{details.message}</p>}
            {details.status === "success" && <RoomInformation room={details.room} />}
        </main>
    );
}

function RoomInformation({ room }: { room: Room }) {
    const loadIssues = useCallback(() => getRoomIssues(room.id), [room.id]);
    const { result: issues, reload: reloadIssues } = useApiData(loadIssues);
    const [date, setDate] = useState(() => nextOpenDay());
    const [today] = useState(() => dateValue(new Date()));
    const { freeRooms, loading, closed, error, refresh } = useAvailability(date);
    // le planning est relu après chaque réservation
    const [scheduleVersion, setScheduleVersion] = useState(0);
    const favorites = useFavorites();

    return (
        <>
            <div className="split">
                <div>
                    <h1 className="title">{room.name}</h1>
                    <dl className="facts">
                        <div><dt>Bâtiment</dt><dd>{room.buildingName}</dd></div>
                        <div><dt>Étage</dt><dd>{floorText(room.floor)}</dd></div>
                        <div><dt>Capacité</dt><dd>{room.capacity} places</dd></div>
                        <div><dt>Type</dt><dd>{ROOM_TYPE_LABELS[room.type]}</dd></div>
                        <div><dt>Équipement</dt><dd>{room.equipment.map((item) => item.name).join(", ") || "Aucun"}</dd></div>
                    </dl>
                    <div className="row room-tools">
                        <FavoriteButton name={room.name} active={favorites.has(room.id)} onToggle={() => favorites.toggle(room.id)} withText />
                        <ReportProblem room={room} onReported={reloadIssues} />
                    </div>
                    {favorites.error && <p className="alert alert-error" role="alert" style={{ marginTop: 16 }}>{favorites.error}</p>}
                </div>
                <section className="card stack" aria-label="Réserver cette salle">
                    <h2 className="heading">Réserver</h2>
                    <label className="field">Date
                        <input className="input" type="date" min={today} value={date} onChange={(event) => setDate(event.target.value)} />
                    </label>
                    {error && <p className="alert alert-error" role="alert">{error}</p>}
                    {closed && <p className="alert alert-info">Choisissez un jour du lundi au samedi.</p>}
                    {loading && <p className="muted" role="status">Recherche des créneaux libres…</p>}
                    {!closed && freeRooms && (
                        <>
                            <p className="muted">Choisissez une heure, puis une autre pour prolonger.</p>
                            <BookingPanel key={date} room={room} date={date} hours={HOURS} freeRooms={freeRooms}
                                          onChanged={() => { refresh(); setScheduleVersion((version) => version + 1); }} />
                        </>
                    )}
                </section>
            </div>
            {/* SC-60 : affiché seulement s'il y a un problème en cours (ou si le chargement a échoué) */}
            {issues.status === "error" && <ApiState result={issues} />}
            {issues.status === "ready" && issues.data.length > 0 && (
                <section className="card room-issues" aria-label="Problèmes signalés">
                    <h2 className="heading">Problèmes signalés</h2>
                    <div className="issue-tiles">
                        {issues.data.map((issue) => (
                            <article className="issue-tile" key={issue.id}>
                                <span className={`badge ${issue.status === "IN_PROGRESS" ? "badge-blue" : "badge-orange"}`}>
                                    {ISSUE_STATUS_LABELS[issue.status]}
                                </span>
                                <p>{issue.description}</p>
                                <p className="muted small">Signalé le {dayText(issue.createdAt).toLowerCase()}</p>
                            </article>
                        ))}
                    </div>
                </section>
            )}
            <RoomWeeklySchedule key={scheduleVersion} roomId={room.id} />
        </>
    );
}
