import api from "./axios";

export type RoomType = "TD" | "WORK" | "LABORATORY" | "AMPHITHEATER";

export interface RoomEquipment {
    id: number;
    name: string;
}

export interface Room {
    id: number;
    name: string;
    capacity: number;
    type: RoomType;
    buildingId: number;
    buildingName: string;
    floor?: number | null;
    equipment: RoomEquipment[];
}

export const ROOM_TYPE_LABELS: Record<RoomType, string> = {
    WORK: "Salle de travail",
    TD: "Salle de TD",
    LABORATORY: "Laboratoire",
    AMPHITHEATER: "Amphithéâtre",
};

export function floorText(floor?: number | null): string {
    if (floor === null || floor === undefined) return "Étage non renseigné";
    return floor === 0 ? "Rez-de-chaussée" : `Étage ${floor}`;
}

export async function getRooms(): Promise<Room[]> {
    const { data } = await api.get<Room[]>("/rooms");
    return data;
}

/** Salles libres sur tout le créneau, toutes réservations confondues (SC-14). */
export async function findAvailableRooms(start: string, end: string): Promise<Room[]> {
    const { data } = await api.get<Room[]>("/rooms", { params: { start, end } });
    return data;
}

/** Fiche détaillée d'une salle (SC-35). */
export async function getRoom(roomId: string, signal?: AbortSignal): Promise<Room> {
    const { data } = await api.get<Room>(`/rooms/${encodeURIComponent(roomId)}`, { signal });
    return data;
}

/** SC-36 : occupation d'une salle pendant une semaine. */
export interface RoomSchedule {
    weekStart: string;
    days: { date: string; slots: RoomScheduleSlot[] }[];
}

export interface RoomScheduleSlot {
    start: string;
    end: string;
    occupied: boolean;
    /** Renseigné seulement pour un administrateur. */
    bookedBy?: string;
}

export async function getRoomSchedule(roomId: number, weekStart: string | undefined, signal: AbortSignal): Promise<RoomSchedule> {
    const { data } = await api.get<RoomSchedule>(`/rooms/${roomId}/schedule`, { params: { weekStart }, signal });
    return data;
}
