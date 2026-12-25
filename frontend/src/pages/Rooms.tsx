import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { apiErrorMessage } from "../api/errors";
import { searchRooms, type Room } from "../api/rooms";
import "./Rooms.css";

type SearchState =
    | { status: "idle" | "loading" }
    | { status: "success"; rooms: Room[]; hasSlot: boolean; hasFilters: boolean }
    | { status: "error"; message: string };

export default function Rooms() {
    const [search, setSearch] = useState<SearchState>({ status: "idle" });
    const isLoading = search.status === "loading";

    async function handleSearch(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        const fields = new FormData(event.currentTarget);
        const date = fields.get("date");
        const startTime = fields.get("start");
        const endTime = fields.get("end");
        const hasSlot = Boolean(date || startTime || endTime);
        const capacity = fields.get("minCapacity");
        const minCapacity = capacity ? Number(capacity) : undefined;
        const equipment = fields.getAll("equipment").map(String);

        if (hasSlot && (!date || !startTime || !endTime)) {
            setSearch({ status: "error", message: "Renseignez la date, le début et la fin du créneau." });
            return;
        }
        if (startTime && endTime && endTime <= startTime) {
            setSearch({ status: "error", message: "La fin du créneau doit être après le début." });
            return;
        }

        setSearch({ status: "loading" });
        try {
            const rooms = await searchRooms({
                start: hasSlot ? `${date}T${startTime}` : undefined,
                end: hasSlot ? `${date}T${endTime}` : undefined,
                minCapacity,
                equipment,
            });
            setSearch({ status: "success", rooms, hasSlot, hasFilters: minCapacity !== undefined || equipment.length > 0 });
        } catch (error) {
            setSearch({ status: "error", message: apiErrorMessage(error) });
        }
    }

    return (
        <section className="rooms-page" aria-labelledby="rooms-title">
            <h1 id="rooms-title">Salles</h1>
            <form onSubmit={handleSearch} onChange={() => setSearch({ status: "idle" })}>
                <fieldset disabled={isLoading}>
                    <legend>Critères de recherche</legend>
                    <label>Capacité minimale <input type="number" name="minCapacity" min="1" step="1" /></label>
                    <label className="room-equipment-filter">
                        <input type="checkbox" name="equipment" value="Projecteur" /> Vidéoprojecteur
                    </label>
                    <label className="room-equipment-filter">
                        <input type="checkbox" name="equipment" value="Ordinateur portable" /> Ordinateurs
                    </label>
                </fieldset>
                <fieldset disabled={isLoading}>
                    <legend>Créneau facultatif (heure locale du campus)</legend>
                    <label>Date <input type="date" name="date" /></label>
                    <label>Début <input type="time" name="start" /></label>
                    <label>Fin <input type="time" name="end" /></label>
                </fieldset>
                <button type="submit" disabled={isLoading}>Rechercher</button>
            </form>

            <div role="status">
                {isLoading && <p>Recherche des salles…</p>}
                {search.status === "success" && search.rooms.length === 0 && (
                    <p>{search.hasSlot && !search.hasFilters
                        ? "Aucune salle disponible sur ce créneau"
                        : "Aucune salle ne correspond à vos critères"}</p>
                )}
                {search.status === "success" && search.rooms.length > 0 && (
                    <ul className="rooms-list" aria-label={search.hasSlot ? "Salles disponibles" : "Salles trouvées"}>
                        {search.rooms.map((room) => (
                            <li key={room.id}>
                                <h2><Link to={`/rooms/${room.id}`}>{room.name}</Link></h2>
                                <p>Capacité : {room.capacity}</p>
                                <p>Bâtiment : {room.buildingName}</p>
                            </li>
                        ))}
                    </ul>
                )}
            </div>
            {search.status === "error" && <p role="alert">{search.message}</p>}
        </section>
    );
}
