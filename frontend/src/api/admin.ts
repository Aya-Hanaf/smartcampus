import api from "./axios";
import type { Role } from "./auth";
import type { Room, RoomType } from "./rooms";

/*
 * Seul PATCH /admin/users/{id}/role existe déjà sur le backend. Les autres routes sont celles que
 * les pages d'administration attendent ; tant qu'elles manquent, les pages l'indiquent clairement.
 */

export interface AdminUser {
    id: number;
    email: string;
    fullName: string;
    role: Role;
}

export interface RoomInput {
    name: string;
    capacity: number;
    type: RoomType;
    floor: number | null;
    buildingId: number;
    equipmentIds: number[];
}

export interface AmphitheaterRequest {
    id: number;
    roomName: string;
    buildingName: string;
    start: string;
    end: string;
    requesterName: string;
    requesterEmail: string;
}

export interface Occupation {
    roomCount: number;
    activeBookings: number;
    pendingRequests: number;
    utilization: { roomId: number; roomName: string; buildingName: string; bookings: number }[];
}

export async function getUsers(): Promise<AdminUser[]> {
    const { data } = await api.get<AdminUser[]>("/admin/users");
    return data;
}

/** SC-32 : attribuer un rôle. */
export async function changeUserRole(id: number, role: Role): Promise<void> {
    await api.patch(`/admin/users/${id}/role`, { role });
}

export async function createRoom(room: RoomInput): Promise<Room> {
    const { data } = await api.post<Room>("/admin/rooms", room);
    return data;
}

export async function updateRoom(id: number, room: RoomInput): Promise<Room> {
    const { data } = await api.patch<Room>(`/admin/rooms/${id}`, room);
    return data;
}

export async function deleteRoom(id: number): Promise<void> {
    await api.delete(`/admin/rooms/${id}`);
}

export async function getAmphitheaterRequests(): Promise<AmphitheaterRequest[]> {
    const { data } = await api.get<AmphitheaterRequest[]>("/admin/amphitheater-requests");
    return data;
}

export async function approveRequest(id: number): Promise<void> {
    await api.patch(`/admin/amphitheater-requests/${id}`, { status: "CONFIRMED" });
}

/** Le motif est envoyé à l'enseignant par e-mail (SC-47). */
export async function refuseRequest(id: number, reason: string): Promise<void> {
    await api.patch(`/admin/amphitheater-requests/${id}`, { status: "CANCELLED", reason });
}

export async function getOccupation(): Promise<Occupation> {
    const { data } = await api.get<Occupation>("/admin/occupation");
    return data;
}

