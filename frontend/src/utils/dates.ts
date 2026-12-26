/** Dates échangées avec l'API : heures locales du campus, sans fuseau (ex. "2026-12-28T10:00:00"). */

export const OPENING_HOUR = 8;
export const CLOSING_HOUR = 19;

export function pad(value: number): string {
    return String(value).padStart(2, "0");
}

export function hourText(hour: number): string {
    return `${pad(hour)}:00`;
}

/** Date au format attendu par <input type="date">. */
export function dateValue(date: Date): string {
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

export function localDateTime(date: string, hour: number): string {
    return `${date}T${hourText(hour)}:00`;
}

export function isSunday(date: string): boolean {
    return new Date(`${date}T12:00:00`).getDay() === 0;
}

/** Premier jour où il reste au moins un créneau à réserver (jamais un dimanche). */
export function nextOpenDay(now = new Date()): string {
    const day = new Date(now);
    if (day.getHours() >= CLOSING_HOUR - 1) day.setDate(day.getDate() + 1);
    if (day.getDay() === 0) day.setDate(day.getDate() + 1);
    return dateValue(day);
}

function capitalize(text: string): string {
    return text.charAt(0).toUpperCase() + text.slice(1);
}

/** "Lundi 28 décembre" */
export function dayText(value: string): string {
    const date = new Date(value.length === 10 ? `${value}T12:00:00` : value);
    return capitalize(new Intl.DateTimeFormat("fr-FR", { weekday: "long", day: "numeric", month: "long" }).format(date));
}

/** "Aujourd’hui", "Demain" ou "Lundi 28 décembre" */
export function relativeDayText(value: string, now = new Date()): string {
    const day = value.slice(0, 10);
    const tomorrow = new Date(now);
    tomorrow.setDate(tomorrow.getDate() + 1);
    if (day === dateValue(now)) return "Aujourd’hui";
    if (day === dateValue(tomorrow)) return "Demain";
    return dayText(value);
}

/** "4 janv." */
export function shortDayText(value: string): string {
    return new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "short" }).format(new Date(`${value.slice(0, 10)}T12:00:00`));
}

/** "10:00" */
export function timeText(value: string): string {
    return value.slice(11, 16);
}

/** Heure de début ou de fin décalée de quelques minutes, ex. "13:50". */
export function shiftedTimeText(value: string, minutes: number): string {
    const date = new Date(new Date(value).getTime() + minutes * 60_000);
    return `${pad(date.getHours())}:${pad(date.getMinutes())}`;
}
