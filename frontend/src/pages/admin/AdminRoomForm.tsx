import { useState, type FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { createRoom, getAdminRooms, getRoomFormOptions, updateRoom, type RoomFormOptions } from "../../api/admin";
import { apiErrorMessage } from "../../api/errors";
import { ROOM_TYPE_LABELS, type Room, type RoomType } from "../../api/rooms";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";
import RoomTile from "./RoomTile";

/** Ajouter une salle, ou modifier une salle existante. */
export default function AdminRoomForm() {
    const { roomId } = useParams<"roomId">();
    const { result } = useApiData(getAdminRooms);
    const { result: options } = useApiData(getRoomFormOptions);
    const room = result.status === "ready" ? result.data.find((item) => String(item.id) === roomId) : undefined;

    return (
        <>
            <p style={{ marginTop: 28 }}><Link to="/admin/rooms" className="back-link">Toutes les salles</Link></p>
            <ApiState result={result} />
            <ApiState result={options} />
            {result.status === "ready" && options.status === "ready" && (roomId && !room
                ? <p className="alert alert-error" role="alert">Salle introuvable.</p>
                : <RoomForm key={roomId ?? "new"} options={options.data} room={room} />)}
        </>
    );
}

function RoomForm({ options, room }: { options: RoomFormOptions; room?: Room }) {
    const navigate = useNavigate();
    const [name, setName] = useState(room?.name ?? "");
    const [capacity, setCapacity] = useState(String(room?.capacity ?? 10));
    const [floor, setFloor] = useState(String(room ? room.floor ?? "" : 0));
    const [type, setType] = useState<RoomType>(room?.type ?? "WORK");
    const [buildingId, setBuildingId] = useState(room?.buildingId ?? options.buildings[0]?.id ?? 0);
    const [equipmentIds, setEquipmentIds] = useState<number[]>(room?.equipment.map((item) => item.id) ?? []);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const buildings = new Map(options.buildings.map(({ id, name }) => [id, name] as const));
    const equipment = new Map(options.equipment.map(({ id, name }) => [id, name] as const));

    async function save(event: FormEvent) {
        event.preventDefault();
        setError(null);
        if (!name.trim() || !Number.isInteger(Number(capacity)) || Number(capacity) < 1 || !buildingId) {
            setError("Indiquez un nom, un bâtiment et un nombre entier de places.");
            return;
        }
        setSaving(true);
        const input = {
            name: name.trim(), capacity: Number(capacity), type, buildingId, equipmentIds,
            floor: floor === "" ? null : Number(floor),
        };
        try {
            if (room) await updateRoom(room.id, input);
            else await createRoom(input);
            navigate("/admin/rooms", { state: { message: room ? `${input.name} est modifiée.` : `${input.name} est ajoutée.` } });
        } catch (err) {
            setError(apiErrorMessage(err));
            setSaving(false);
        }
    }

    return (
        <div className="split">
            <div>
                <h1 className="title" style={{ marginTop: 0 }}>{room ? "Modifier la salle" : "Ajouter une salle"}</h1>
                <RoomTile className="room-preview" name={name || "Nom de la salle"} capacity={capacity || "0"}
                          detail={`${ROOM_TYPE_LABELS[type]}, ${buildings.get(buildingId) ?? ""}`} />
            </div>
            <form className="card stack" aria-label="Salle" onSubmit={save} noValidate>
                <label className="field">Nom
                    <input className="input" type="text" maxLength={100} value={name} onChange={(event) => setName(event.target.value)} />
                </label>
                <div className="two-columns">
                    <label className="field">Places
                        <input className="input" type="number" min="1" value={capacity} onChange={(event) => setCapacity(event.target.value)} />
                    </label>
                    <label className="field">Étage (0 = rez-de-chaussée)
                        <input className="input" type="number" value={floor} onChange={(event) => setFloor(event.target.value)} />
                    </label>
                </div>
                <label className="field">Type
                    <select className="input" value={type} onChange={(event) => setType(event.target.value as RoomType)}>
                        {Object.entries(ROOM_TYPE_LABELS).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                    </select>
                </label>
                <label className="field">Bâtiment
                    <select className="input" value={buildingId} onChange={(event) => setBuildingId(Number(event.target.value))}>
                        {[...buildings].map(([id, label]) => <option key={id} value={id}>{label}</option>)}
                    </select>
                </label>
                <fieldset>
                    <legend>Équipement</legend>
                    <div className="chips">
                        {[...equipment].map(([id, label]) => (
                            <label className="chip" key={id}>
                                <input type="checkbox" checked={equipmentIds.includes(id)} onChange={(event) =>
                                    setEquipmentIds(event.target.checked ? [...equipmentIds, id] : equipmentIds.filter((item) => item !== id))} />
                                {label}
                            </label>
                        ))}
                    </div>
                </fieldset>
                {error && <p className="alert alert-error" role="alert" style={{ marginTop: 0 }}>{error}</p>}
                <div className="row">
                    <button type="submit" className="btn" disabled={saving}>{saving ? "Enregistrement…" : "Enregistrer la salle"}</button>
                    <Link to="/admin/rooms" className="btn btn-line">Annuler</Link>
                </div>
            </form>
        </div>
    );
}
