import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { getUser } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import { floorText, getRooms, type Room } from "../api/rooms";
import BookingPanel from "../components/BookingPanel";
import FavoriteButton from "../components/FavoriteButton";
import { useFavorites } from "../components/useFavorites";
import { HOURS, useAvailability } from "../components/useAvailability";
import { CLOSING_HOUR, dateValue, dayText, hourText, nextOpenDay, OPENING_HOUR } from "../utils/dates";
import "./Rooms.css";

/** Rechercher une salle libre et la réserver. */
export default function Rooms() {
    const [rooms, setRooms] = useState<Room[] | null>(null);
    const [roomsError, setRoomsError] = useState<string | null>(null);
    const [date, setDate] = useState(() => nextOpenDay());
    const [from, setFrom] = useState(OPENING_HOUR);
    const [to, setTo] = useState(CLOSING_HOUR);
    const [capacity, setCapacity] = useState("");
    const [building, setBuilding] = useState("");
    const [equipment, setEquipment] = useState("");
    const { freeRooms, loading, closed, error, refresh } = useAvailability(date);
    const favorites = useFavorites();
    const [today] = useState(() => dateValue(new Date()));
    // salle qu'on vient de réserver : elle reste affichée (avec son message) même si elle n'a plus de créneau libre
    const [keptRoom, setKeptRoom] = useState<number | null>(null);
    const role = getUser()?.role;

    useEffect(() => {
        let active = true;
        getRooms()
            .then((list) => { if (active) setRooms(list); })
            .catch((err) => { if (active) setRoomsError(apiErrorMessage(err)); });
        return () => { active = false; };
    }, []);

    const buildings = useMemo(() => {
        const names = new Map((rooms ?? []).map((room) => [String(room.buildingId), room.buildingName]));
        return [...names].sort((a, b) => a[1].localeCompare(b[1]));
    }, [rooms]);

    const equipmentNames = useMemo(() =>
        [...new Set((rooms ?? []).flatMap((room) => room.equipment.map((item) => item.name)))].sort((a, b) => a.localeCompare(b)),
    [rooms]);

    const hours = HOURS.filter((hour) => hour >= from && hour < to);

    // les filtres s'appliquent tout de suite, sans recharger la page
    const visibleRooms = (rooms ?? []).filter((room) =>
        (role !== "STUDENT" || room.type === "WORK")      // SC-16 : les étudiants réservent les salles de travail
        && (!capacity || room.capacity >= Number(capacity))
        && (!building || String(room.buildingId) === building)
        && (!equipment || room.equipment.some((item) => item.name === equipment))
        && (!freeRooms || room.id === keptRoom || hours.some((hour) => freeRooms.get(hour)?.has(room.id))));
    visibleRooms.sort((a, b) => Number(favorites.has(b.id)) - Number(favorites.has(a.id)));   // favoris d'abord

    const failure = roomsError ?? error;

    return (
        <main className="wrap">
            <h1 className="title title-center">Trouvez votre salle</h1>
            <p className="lead lead-center">
                {role === "STUDENT"
                    ? "Choisissez une heure, puis une autre pour prolonger, jusqu’à 3 heures."
                    : "Choisissez une heure, puis une autre pour prolonger."}
            </p>

            <form className="card filters" aria-label="Filtres" onSubmit={(event) => event.preventDefault()}>
                <label className="field">Date
                    <input className="input" type="date" min={today} value={date} onChange={(event) => {
                        setDate(event.target.value);
                        setKeptRoom(null);
                    }} />
                </label>
                <label className="field">De
                    <select className="input" value={from} onChange={(event) => {
                        const hour = Number(event.target.value);
                        setFrom(hour);
                        if (to <= hour) setTo(hour + 1);
                    }}>
                        {HOURS.map((hour) => <option key={hour} value={hour}>{hourText(hour)}</option>)}
                    </select>
                </label>
                <label className="field">À
                    <select className="input" value={to} onChange={(event) => {
                        const hour = Number(event.target.value);
                        setTo(hour);
                        if (from >= hour) setFrom(hour - 1);
                    }}>
                        {HOURS.map((hour) => <option key={hour} value={hour + 1}>{hourText(hour + 1)}</option>)}
                    </select>
                </label>
                <label className="field">Places minimum
                    <input className="input" type="number" min="1" inputMode="numeric" value={capacity} onChange={(event) => setCapacity(event.target.value)} />
                </label>
                <label className="field">Bâtiment
                    <select className="input" value={building} onChange={(event) => setBuilding(event.target.value)}>
                        <option value="">Tous</option>
                        {buildings.map(([id, name]) => <option key={id} value={id}>{name}</option>)}
                    </select>
                </label>
                <label className="field">Équipement
                    <select className="input" value={equipment} onChange={(event) => setEquipment(event.target.value)}>
                        <option value="">Tous</option>
                        {equipmentNames.map((name) => <option key={name}>{name}</option>)}
                    </select>
                </label>
            </form>

            {favorites.error && <p className="alert alert-error" role="alert" style={{ marginTop: 24 }}>{favorites.error}</p>}
            {failure ? (
                <p className="alert alert-error" role="alert" style={{ marginTop: 32 }}>{failure}</p>
            ) : closed ? (
                <div className="card state">
                    <p className="subheading">{date ? "Le campus est fermé le dimanche" : "Choisissez une date"}</p>
                    <p className="muted">Les salles sont ouvertes du lundi au samedi, de 8 h à 19 h.</p>
                </div>
            ) : loading || !rooms || !freeRooms ? (
                <div className="card state" role="status"><p className="muted">Recherche des salles libres…</p></div>
            ) : visibleRooms.length === 0 ? (
                <div className="card state" role="status">
                    <p className="subheading">Aucune salle libre avec ces filtres</p>
                    <p className="muted">Essayez une autre date, un autre horaire ou moins de filtres.</p>
                </div>
            ) : (
                <section className="cards room-cards" aria-label={`Salles disponibles, ${dayText(date)}`}>
                    {visibleRooms.map((room) => (
                        <article className="card room-card" key={room.id}>
                            <div className="room-card-head">
                                <div>
                                    <h2 className="subheading">{room.name}</h2>
                                    <p className="muted">
                                        {room.buildingName}, {floorText(room.floor).toLowerCase()}<br />
                                        {room.equipment.map((item) => item.name).join(", ") || "Aucun équipement"}
                                    </p>
                                </div>
                                <span className="room-seats">{room.capacity} places</span>
                                <FavoriteButton name={room.name} active={favorites.has(room.id)} onToggle={() => favorites.toggle(room.id)} />
                            </div>
                            <BookingPanel key={date} room={room} date={date} hours={hours} freeRooms={freeRooms}
                                          onChanged={() => { setKeptRoom(room.id); refresh(); }} />
                            <Link to={`/rooms/${room.id}`} className="btn btn-line">Voir la salle</Link>
                        </article>
                    ))}
                </section>
            )}

            {role !== "STUDENT" && (
                <section className="weekly-banner" aria-label="Réservation hebdomadaire">
                    <p>Réservez le même créneau chaque semaine.</p>
                    <Link to="/rooms/weekly" className="btn btn-light">Créer une série</Link>
                </section>
            )}
        </main>
    );
}
