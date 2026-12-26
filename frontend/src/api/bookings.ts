import api from "./axios";

export type BookingStatus = "PENDING" | "CONFIRMED" | "CANCELLED" | "RELEASED" | "REFUSED";

export interface Booking {
    id: number;
    roomId: number;
    roomName: string;
    buildingName: string;
    start: string;
    end: string;
    status: BookingStatus;
    checkedInAt: string | null;   // SC-62
    seriesId: string | null;      // SC-40
}

export interface RecurringRequest {
    roomId: number;
    firstDate: string;
    untilDate: string;
    startTime: string;
    endTime: string;
}

export interface Occurrence {
    date: string;
    available: boolean;
    reason: string | null;
}

export interface RecurringResult {
    seriesId: string;
    created: Booking[];
    skipped: Occurrence[];
}

export async function getMyBookings(): Promise<Booking[]> {
    const { data } = await api.get<Booking[]>("/bookings/me");
    return data;
}

export async function createBooking(roomId: number, start: string, end: string): Promise<Booking> {
    const { data } = await api.post<Booking>("/bookings", { roomId, start, end });
    return data;
}

/** SC-40 : semaines libres et semaines déjà prises, avant de valider. */
export async function previewSeries(request: RecurringRequest): Promise<Occurrence[]> {
    const { data } = await api.post<Occurrence[]>("/bookings/recurring/preview", request);
    return data;
}

export async function createSeries(request: RecurringRequest): Promise<RecurringResult> {
    const { data } = await api.post<RecurringResult>("/bookings/recurring", request);
    return data;
}

export async function cancelBooking(id: number): Promise<void> {
    await api.delete(`/bookings/${id}`);
}

export async function cancelSeries(seriesId: string): Promise<void> {
    await api.delete(`/bookings/series/${seriesId}`);
}

/** SC-39 : la salle ne change pas, seulement le créneau. */
export async function rescheduleBooking(id: number, start: string, end: string): Promise<Booking> {
    const { data } = await api.put<Booking>(`/bookings/${id}`, { start, end });
    return data;
}

/** SC-62 : confirmer sa présence. */
export async function checkIn(id: number): Promise<Booking> {
    const { data } = await api.post<Booking>(`/bookings/${id}/check-in`);
    return data;
}

/** SC-63 : réservations à venir au format .ics. */
export async function getCalendarFile(): Promise<Blob> {
    const { data } = await api.get<Blob>("/bookings/me.ics", { responseType: "blob" });
    return data;
}
