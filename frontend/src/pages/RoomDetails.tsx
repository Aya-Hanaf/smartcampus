import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { apiErrorMessage } from "../api/errors";
import { getRoom, type DetailedRoom, type RoomType } from "../api/rooms";
import RoomWeeklySchedule from "../components/RoomWeeklySchedule";
import "./Rooms.css";

const roomTypeLabels: Record<RoomType, string> = {
    TD: "Salle de TD",
    WORK: "Salle de travail",
    LABORATORY: "Laboratoire",
    AMPHITHEATER: "Amphithéâtre",
};

type DetailsState =
    | { status: "loading" }
    | { status: "success"; room: DetailedRoom }
    | { status: "error"; message: string };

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
        <section className="rooms-page" aria-labelledby="room-details-title">
            <div className="room-details">
                <Link to="/rooms">Retour aux salles</Link>
                <h1 id="room-details-title">{details.status === "success" ? details.room.name : "Fiche de la salle"}</h1>
                {details.status === "loading" && <p role="status">Chargement de la fiche…</p>}
                {details.status === "error" && <p role="alert">{details.message}</p>}
                {details.status === "success" && <RoomInformation room={details.room} />}
            </div>
            {details.status === "success" && <RoomWeeklySchedule roomId={details.room.id} />}
        </section>
    );
}

function RoomInformation({ room }: { room: DetailedRoom }) {
    return (
        <>
            <dl>
                <dt>Bâtiment</dt><dd>{room.buildingName}</dd>
                <dt>Étage</dt><dd>{room.floor === 0 ? "Rez-de-chaussée" : (room.floor ?? "Non renseigné")}</dd>
                <dt>Capacité</dt><dd>{room.capacity}</dd>
                <dt>Type</dt><dd>{roomTypeLabels[room.type]}</dd>
            </dl>
            <h2>Équipements</h2>
            {room.equipment.length === 0 ? <p>Aucun équipement.</p> : (
                <ul>
                    {room.equipment.map((equipment) => <li key={equipment.id}>{equipment.name}</li>)}
                </ul>
            )}
        </>
    );
}
