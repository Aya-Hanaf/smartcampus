import { useCallback, useEffect, useState } from "react";
import { apiErrorMessage } from "../api/errors";
import { findAvailableRooms } from "../api/rooms";
import { CLOSING_HOUR, isSunday, localDateTime, OPENING_HOUR } from "../utils/dates";

export const HOURS = Array.from({ length: CLOSING_HOUR - OPENING_HOUR }, (_, i) => OPENING_HOUR + i);

/** Pour chaque heure, les identifiants des salles libres. */
export type FreeRooms = Map<number, Set<number>>;

interface Loaded {
    key: string;
    freeRooms: FreeRooms | null;
    error: string | null;
}

/**
 * Disponibilité des salles pour une journée. Seul le backend sait quelles salles sont prises
 * par les autres utilisateurs : on lui demande les salles libres heure par heure (SC-14).
 */
export function useAvailability(date: string) {
    const [loaded, setLoaded] = useState<Loaded | null>(null);
    const [version, setVersion] = useState(0);
    const key = `${date}|${version}`;
    const closed = !date || isSunday(date);

    useEffect(() => {
        if (closed) return;
        let active = true;
        const hours = HOURS.filter((hour) => new Date(localDateTime(date, hour)).getTime() > Date.now());
        Promise.all(hours.map(async (hour) => {
            const free = await findAvailableRooms(localDateTime(date, hour), localDateTime(date, hour + 1));
            return [hour, new Set(free.map((room) => room.id))] as const;
        }))
            .then((entries) => {
                if (active) setLoaded({ key, freeRooms: new Map(entries), error: null });
            })
            .catch((err) => {
                if (active) setLoaded({ key, freeRooms: null, error: apiErrorMessage(err) });
            });
        return () => { active = false; };
    }, [date, key, closed]);

    const refresh = useCallback(() => setVersion((v) => v + 1), []);
    // pendant une actualisation du même jour, on garde les créneaux affichés
    const current = loaded?.key.startsWith(`${date}|`) ? loaded : null;
    return {
        closed,
        loading: !closed && !current,
        freeRooms: current?.freeRooms ?? null,
        error: current?.error ?? null,
        refresh,
    };
}
