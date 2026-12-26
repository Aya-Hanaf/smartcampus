import api from "./axios";
import type { Role } from "./auth";
import type { Room, RoomType } from "./rooms";

export interface AdminUser {
    id: number;
    email: string;
    fullName: string;
    role: Role;
    active: boolean;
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

export async function changeUserStatus(id: number, active: boolean): Promise<void> {
    await api.patch(`/admin/users/${id}/status`, { active });
}

export async function createRoom(room: RoomInput): Promise<Room> {
    const { data } = await api.post<Room>("/admin/rooms", room);
    return data;
}

export async function updateRoom(id: number, room: RoomInput): Promise<Room> {
    const { data } = await api.patch<Room>(`/admin/rooms/${id}`, room);
    return data;
}

export type AdminRoom = Room & { active: boolean };
export type AffectedBooking = { id: number; start: string; end: string };
type RoomOption = { id: number; name: string };
export type RoomFormOptions = { buildings: RoomOption[]; equipment: RoomOption[] };

export async function getAdminRooms(): Promise<AdminRoom[]> {
    const { data } = await api.get<{ room: Room; active: boolean }[]>("/admin/rooms");
    return data.map(({ room, active }) => ({ ...room, active }));
}

export async function getRoomFormOptions(): Promise<RoomFormOptions> {
    const { data } = await api.get<RoomFormOptions>("/admin/rooms/options");
    return data;
}

export async function previewRoomDeactivation(id: number): Promise<AffectedBooking[]> {
    const { data } = await api.get<AffectedBooking[]>(`/admin/rooms/${id}/deactivation-preview`);
    return data;
}

export async function deactivateRoom(id: number, expected: AffectedBooking[]): Promise<AffectedBooking[]> {
    const { data } = await api.post<AffectedBooking[]>(`/admin/rooms/${id}/deactivate`, expected);
    return data;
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

/** SC-56 : un événement du journal de sécurité. */
export interface SecurityEvent {
    id: number;
    type: string;
    at: string;
    details: string | null;
    userId: number | null;
    userFullName: string | null;
    userEmail: string | null;
    /** Vrai si le compte est verrouillé en ce moment. */
    userLocked: boolean;
}

export async function getSecurityEvents(): Promise<SecurityEvent[]> {
    const { data } = await api.get<SecurityEvent[]>("/admin/audit-events");
    return data;
}

/** SC-57 : déverrouiller un compte bloqué après 3 échecs de connexion. */
export async function unlockUser(id: number): Promise<void> {
    await api.post(`/admin/users/${id}/unlock`);
}
