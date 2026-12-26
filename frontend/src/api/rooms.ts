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

export type RoomSchedule = {
    weekStart: string;
    days: { date: string; slots: RoomScheduleSlot[] }[];
};

export type RoomScheduleSlot = {
    start: string;
    end: string;
    occupied: boolean;
    bookedBy?: string;
};

export type RoomSearchFilters = {
    start?: string;
    end?: string;
    minCapacity?: number;
    equipment?: string[];
};

export async function searchRooms({ equipment, ...filters }: RoomSearchFilters): Promise<Room[]> {
    const { data } = await api.get<Room[]>("/rooms", {
        params: { ...filters, equipment: equipment?.length ? equipment.join(",") : undefined },
    });
    return data;
}

export async function getRoom(roomId: string, signal: AbortSignal): Promise<DetailedRoom> {
    const { data } = await api.get<DetailedRoom>(`/rooms/${encodeURIComponent(roomId)}`, { signal });
    return data;
}

export async function getRoomSchedule(roomId: number, weekStart: string | undefined, signal: AbortSignal): Promise<RoomSchedule> {
    const { data } = await api.get<RoomSchedule>(`/rooms/${roomId}/schedule`, { params: { weekStart }, signal });
    return data;
}
