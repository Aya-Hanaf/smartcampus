import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { apiErrorMessage } from "../api/errors";
import { floorText, getRoom, ROOM_TYPE_LABELS, type Room } from "../api/rooms";
import BookingPanel from "../components/BookingPanel";
import FavoriteButton from "../components/FavoriteButton";
import ReportProblem from "../components/ReportProblem";
import { useFavorites } from "../components/useFavorites";
import RoomWeeklySchedule from "../components/RoomWeeklySchedule";
import { HOURS, useAvailability } from "../components/useAvailability";
import { dateValue, nextOpenDay } from "../utils/dates";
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
                        <ReportProblem room={room} />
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
            <RoomWeeklySchedule key={scheduleVersion} roomId={room.id} />
        </>
    );
}
