import { useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { deleteRoom } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import { getRooms, ROOM_TYPE_LABELS, type Room } from "../../api/rooms";
import ApiState from "../../components/ApiState";
import ConfirmDialog from "../../components/ConfirmDialog";
import { useApiData } from "../../components/useApiData";
import RoomTile from "./RoomTile";

export default function AdminRooms() {
    const location = useLocation();
    const { result, reload } = useApiData(getRooms);
    const [target, setTarget] = useState<Room | null>(null);
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>((location.state as { message?: string } | null)?.message ?? null);

    async function confirmDelete() {
        if (!target) return;
        setBusy(true);
        setError(null);
        try {
            await deleteRoom(target.id);
            setInfo(`${target.name} est supprimée.`);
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
            <ApiState result={result} />
            {buildings.map((building) => (
                <section className="admin-group" key={building} aria-label={building}>
                    <h2 className="heading">{building}</h2>
                    <div className="cards">
                        {rooms.filter((room) => room.buildingName === building).map((room) => (
                            <RoomTile key={room.id} name={room.name} detail={ROOM_TYPE_LABELS[room.type]} capacity={room.capacity}>
                                <div className="row">
                                    <Link to={`/admin/rooms/${room.id}`} className="btn btn-line" aria-label={`Modifier ${room.name}`}>Modifier</Link>
                                    <button type="button" className="btn btn-danger" aria-label={`Supprimer ${room.name}`}
                                            onClick={() => { setError(null); setInfo(null); setTarget(room); }}>Supprimer</button>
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
                <ConfirmDialog title={`Supprimer ${target.name} ?`} confirmLabel="Oui, supprimer" cancelLabel="Garder"
                               busy={busy} error={error} onConfirm={confirmDelete} onClose={() => setTarget(null)}>
                    <p>La salle ne pourra plus être réservée.</p>
                </ConfirmDialog>
            )}
        </>
    );
}
