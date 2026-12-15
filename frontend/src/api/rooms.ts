import api from "./axios";

export type Room = {
    id: number;
    name: string;
    capacity: number;
    buildingName: string;
};

export type RoomType = "TD" | "WORK" | "LABORATORY" | "AMPHITHEATER";

export type DetailedRoom = Room & {
    floor: number | null;
    type: RoomType;
    equipment: { id: number; name: string }[];
};

export async function findAvailableRooms(start: string, end: string): Promise<Room[]> {
    const { data } = await api.get<Room[]>("/rooms", { params: { start, end } });
    return data;
}

export async function getRoom(roomId: string, signal: AbortSignal): Promise<DetailedRoom> {
    const { data } = await api.get<DetailedRoom>(`/rooms/${encodeURIComponent(roomId)}`, { signal });
    return data;
}
