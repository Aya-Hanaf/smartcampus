import { useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { deactivateRoom, getAdminRooms, previewRoomDeactivation, type AdminRoom, type AffectedBooking } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import { ROOM_TYPE_LABELS } from "../../api/rooms";
import ApiState from "../../components/ApiState";
import ConfirmDialog from "../../components/ConfirmDialog";
import { useApiData } from "../../components/useApiData";
import RoomTile from "./RoomTile";

export default function AdminRooms() {
    const location = useLocation();
    const { result, reload } = useApiData(getAdminRooms);
    const [target, setTarget] = useState<AdminRoom | null>(null);
    const [preview, setPreview] = useState<AffectedBooking[]>([]);
    const [cancelled, setCancelled] = useState<AffectedBooking[]>([]);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>((location.state as { message?: string } | null)?.message ?? null);

    async function openDeactivation(room: AdminRoom) {
        setBusy(true);
        setError(null);
        setInfo(null);
        setCancelled([]);
        try {
            setPreview(await previewRoomDeactivation(room.id));
            setTarget(room);
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    async function confirmDeactivation() {
        if (!target) return;
        setBusy(true);
        setError(null);
        try {
            const affected = await deactivateRoom(target.id, preview);
            setCancelled(affected);
            setInfo(`${target.name} est désactivée. Réservations annulées : ${affected.length}.`);
            setTarget(null);
            await reload();
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    const rooms = result.status === "ready" ? result.data : [];
    const buildings = [...new Set(rooms.map((room) => room.buildingName))].sort((a, b) => a.localeCompare(b));

    return (
        <>
            <h1 className="title title-center">Les salles</h1>
            {info && <p className="alert alert-success" role="status">{info}</p>}
            {cancelled.length > 0 && <BookingList bookings={cancelled} />}
            {!target && error && <p className="alert alert-error" role="alert">{error}</p>}
            <ApiState result={result} />
            {buildings.map((building) => (
                <section className="admin-group" key={building} aria-label={building}>
                    <h2 className="heading">{building}</h2>
                    <div className="cards">
                        {rooms.filter((room) => room.buildingName === building).map((room) => (
                            <RoomTile key={room.id} name={room.name} detail={ROOM_TYPE_LABELS[room.type]} capacity={room.capacity}>
                                <div className="row">
                                    <Link to={`/admin/rooms/${room.id}`} className="btn btn-line" aria-label={`Modifier ${room.name}`}>Modifier</Link>
                                    {room.active ? (
                                        <button type="button" className="btn btn-danger" disabled={busy}
                                                aria-label={`Désactiver ${room.name}`}
                                                onClick={() => void openDeactivation(room)}>Désactiver</button>
                                    ) : <span>Désactivée</span>}
                                </div>
                            </RoomTile>
                        ))}
                    </div>
                </section>
            ))}
            {result.status === "ready" && (
                <div className="cards"><Link to="/admin/rooms/new" className="add-tile">Ajouter une salle</Link></div>
            )}
            {target && (
                <ConfirmDialog title={`Désactiver ${target.name} ?`} confirmLabel="Oui, désactiver" cancelLabel="Fermer"
                               busy={busy} error={error} onConfirm={confirmDeactivation}
                               onClose={() => { setTarget(null); setError(null); }}>
                    <p>La salle ne pourra plus être réservée.</p>
                    {preview.length === 0
                        ? <p>Aucune réservation future à annuler.</p>
                        : <><p>Ces réservations seront annulées et leurs auteurs seront notifiés :</p>
                            <BookingList bookings={preview} /></>}
                </ConfirmDialog>
            )}
        </>
    );
}

function BookingList({ bookings }: { bookings: AffectedBooking[] }) {
    return (
        <ul>
            {bookings.map(({ id, start, end }) => (
                <li key={id}>Réservation #{id} — {start.replace("T", " ")} → {end.replace("T", " ")}</li>
            ))}
        </ul>
    );
}
