import { dayText, hourText } from "../utils/dates";

/** Créneau choisi : de start (inclus) à end (exclu), en heures. */
export interface SlotRange {
    start: number;
    end: number;
}

/** "Lundi 28 décembre, 14:00 à 16:00 (2 h)" */
export function rangeText(date: string, range: SlotRange): string {
    return `${dayText(date)}, ${hourText(range.start)} à ${hourText(range.end)} (${range.end - range.start} h)`;
}

/** Un clic commence un créneau ; un clic sur une heure plus tard le prolonge si tout est libre entre les deux. */
export function pickHour(current: SlotRange | null, hour: number, maxHours: number, isFree: (hour: number) => boolean): SlotRange | null {
    if (!current) return { start: hour, end: hour + 1 };
    if (hour === current.start && current.end === hour + 1) return null;
    if (hour >= current.end && hour + 1 - current.start <= maxHours) {
        let free = true;
        for (let h = current.end; h <= hour; h += 1) free = free && isFree(h);
        if (free) return { start: current.start, end: hour + 1 };
    }
    return { start: hour, end: hour + 1 };
}
