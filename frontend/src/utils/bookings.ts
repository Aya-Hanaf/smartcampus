import type { Booking } from "../api/bookings";
import { dayText, shortDayText, timeText } from "./dates";

const MINUTE = 60_000;
/** SC-62 : la présence se confirme de 10 min avant à 15 min après le début. */
export const CHECK_IN_BEFORE = 10;
export const CHECK_IN_AFTER = 15;

const time = (value: string) => new Date(value).getTime();

export function isActive(booking: Booking): boolean {
    return booking.status === "CONFIRMED" || booking.status === "PENDING";
}

/** Réservations valables et pas encore terminées, de la plus proche à la plus lointaine. */
export function upcomingBookings(bookings: Booking[], now: number): Booking[] {
    return bookings.filter((b) => isActive(b) && time(b.end) > now).sort((a, b) => time(a.start) - time(b.start));
}

/** Réservations terminées, annulées ou libérées, de la plus récente à la plus ancienne. */
export function pastBookings(bookings: Booking[], now: number): Booking[] {
    return bookings.filter((b) => !isActive(b) || time(b.end) <= now).sort((a, b) => time(b.start) - time(a.start));
}

/** Une réservation commencée ne peut plus être modifiée ni annulée. */
export function canChange(booking: Booking, now: number): boolean {
    return isActive(booking) && time(booking.start) > now;
}

export function canCheckIn(booking: Booking, now: number): boolean {
    return booking.status === "CONFIRMED" && !booking.checkedInAt
        && now >= time(booking.start) - CHECK_IN_BEFORE * MINUTE
        && now <= time(booking.start) + CHECK_IN_AFTER * MINUTE;
}

/** Une carte : une réservation seule, ou toutes les séances à venir d'une série. */
export interface BookingGroup {
    key: string;
    sessions: Booking[];
}

export function groupBySeries(bookings: Booking[]): BookingGroup[] {
    const groups = new Map<string, Booking[]>();
    for (const booking of bookings) {
        const key = booking.seriesId ?? `booking-${booking.id}`;
        groups.set(key, [...(groups.get(key) ?? []), booking]);
    }
    return [...groups].map(([key, sessions]) => ({ key, sessions }));
}

export function slotText(booking: Booking): string {
    return `${dayText(booking.start)}, ${timeText(booking.start)} à ${timeText(booking.end)}`;
}

/** "Chaque lundi, du 4 janv. au 8 mars" */
export function seriesText(sessions: Booking[]): string {
    const weekday = new Intl.DateTimeFormat("fr-FR", { weekday: "long" }).format(new Date(sessions[0].start));
    return `Chaque ${weekday}, du ${shortDayText(sessions[0].start)} au ${shortDayText(sessions[sessions.length - 1].start)}`;
}
