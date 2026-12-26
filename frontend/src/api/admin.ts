import api from "./axios";
import type { Role } from "./auth";
import type { Booking } from "./bookings";
import type { IssueStatus, RoomIssue } from "./roomExtras";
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
    booking: Booking;
    requesterName: string;
}

export interface AmphitheaterRequestPage {
    bookings: AmphitheaterRequest[];
    hasNext: boolean;
}

export type OccupationPeriod = { from: string; to: string };
export type OccupationRate = { bookedMinutes: number; nominalMinutes: number; percent: number | null };
export type RoomOccupation = {
    roomId: number;
    roomName: string;
    buildingName: string;
    active: boolean;
    rate: OccupationRate;
    requests: number;
    noShows: number;
};

export interface Occupation {
    from: string;
    to: string;
    rooms: RoomOccupation[];
    buildings: { buildingId: number; buildingName: string; rate: OccupationRate }[];
    topRooms: RoomOccupation[];
    noShows: number;
}

export interface AdminIssue {
    issue: RoomIssue;
    roomId: number;
    roomName: string;
    buildingName: string;
    authorName: string;
    authorEmail: string;
}

export async function getAdminIssues(page: number): Promise<{ issues: AdminIssue[]; hasNext: boolean }> {
    const { data } = await api.get<{ issues: AdminIssue[]; hasNext: boolean }>("/admin/issues", { params: { page } });
    return data;
}

export async function updateIssueStatus(id: number, status: IssueStatus): Promise<void> {
    await api.patch(`/admin/issues/${id}`, { status });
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

export async function getAmphitheaterRequests(page: number): Promise<AmphitheaterRequestPage> {
    const { data } = await api.get<AmphitheaterRequestPage>("/admin/bookings/pending", { params: { page } });
    return data;
}

export async function decideAmphitheaterRequest(
    { booking }: AmphitheaterRequest,
    decision: { decision: "APPROVE" } | { decision: "REFUSE"; reason: string },
): Promise<void> {
    await api.patch(`/admin/bookings/${booking.id}/decision`, {
        ...decision,
        expectedStart: booking.start,
        expectedEnd: booking.end,
    });
}

export async function getOccupation(period: OccupationPeriod): Promise<Occupation> {
    const { data } = await api.get<Occupation>("/admin/occupation", { params: period });
    return data;
}

export async function getOccupationCsv(period: OccupationPeriod): Promise<Blob> {
    const { data } = await api.get<Blob>("/admin/stats/occupancy.csv", { params: period, responseType: "blob" });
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
    userLocked: boolean;
}

export interface SecurityEventPage {
    events: SecurityEvent[];
    hasNext: boolean;
}

export async function getSecurityEvents(page: number, type: string): Promise<SecurityEventPage> {
    const { data } = await api.get<SecurityEventPage>("/admin/audit-events", {
        params: { page, size: 25, type: type || undefined },
    });
    return data;
}

/** SC-57 : déverrouiller un compte bloqué après 3 échecs de connexion. */
export async function unlockUser(id: number): Promise<void> {
    await api.patch(`/admin/users/${id}/unlock`);
}

/** SC-58 : fermeture exceptionnelle d'une salle, ou de tout le campus si roomId est vide. */
export interface Closure {
    id: number;
    roomId: number | null;
    start: string;
    end: string;
    reason: string;
}

export async function getClosures(): Promise<Closure[]> {
    const { data } = await api.get<Closure[]>("/admin/closures");
    return data;
}

/** Les réservations touchées sont annulées ; renvoie leur nombre. */
export async function createClosure(closure: Omit<Closure, "id">): Promise<number> {
    const { data } = await api.post<{ cancelledBookingIds: number[] }>("/admin/closures", closure);
    return data.cancelledBookingIds.length;
}

export async function deleteClosure(id: number): Promise<void> {
    await api.delete(`/admin/closures/${id}`);
}
