import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { apiErrorMessage } from "../api/errors";
import { findAvailableRooms, type Room } from "../api/rooms";
import "./Rooms.css";

type SearchState =
    | { status: "idle" | "loading" }
    | { status: "success"; rooms: Room[] }
    | { status: "error"; message: string };

export default function Rooms() {
    const [search, setSearch] = useState<SearchState>({ status: "idle" });
    const isLoading = search.status === "loading";

    async function handleSearch(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        const fields = new FormData(event.currentTarget);
        const date = fields.get("date");
        const start = `${date}T${fields.get("start")}`;
        const end = `${date}T${fields.get("end")}`;

        if (end <= start) {
            setSearch({ status: "error", message: "La fin du créneau doit être après le début." });
            return;
        }

        setSearch({ status: "loading" });
        try {
            const rooms = await findAvailableRooms(start, end);
            setSearch({ status: "success", rooms });
        } catch (error) {
            setSearch({ status: "error", message: apiErrorMessage(error) });
        }
    }

    return (
        <section className="rooms-page" aria-labelledby="rooms-title">
            <h1 id="rooms-title">Salles</h1>
            <form onSubmit={handleSearch} onChange={() => setSearch({ status: "idle" })}>
                <fieldset disabled={isLoading}>
                    <legend>Choisissez un créneau (heure locale du campus)</legend>
                    <label>Date <input type="date" name="date" required /></label>
                    <label>Début <input type="time" name="start" required /></label>
                    <label>Fin <input type="time" name="end" required /></label>
                    <button type="submit">Rechercher</button>
                </fieldset>
            </form>

            <div role="status">
                {isLoading && <p>Recherche des salles disponibles…</p>}
                {search.status === "success" && search.rooms.length === 0 && (
                    <p>Aucune salle disponible sur ce créneau</p>
                )}
                {search.status === "success" && search.rooms.length > 0 && (
                    <ul className="rooms-list" aria-label="Salles disponibles">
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
