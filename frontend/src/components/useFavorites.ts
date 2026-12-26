import { useCallback, useEffect, useState } from "react";
import { apiErrorMessage, isMissingEndpoint } from "../api/errors";
import { addFavorite, getFavoriteIds, removeFavorite } from "../api/roomExtras";

/** SC-61 : salles favorites de l'utilisateur. */
export function useFavorites() {
    const [ids, setIds] = useState<ReadonlySet<number>>(new Set());
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let active = true;
        getFavoriteIds()
            .then((list) => { if (active) setIds(new Set(list)); })
            .catch((err) => {
                // route pas encore disponible : on ne le signale que si l'utilisateur touche à l'étoile
                if (active && !isMissingEndpoint(err)) setError(apiErrorMessage(err));
            });
        return () => { active = false; };
    }, []);

    const toggle = useCallback(async (roomId: number) => {
        setError(null);
        const remove = ids.has(roomId);
        try {
            await (remove ? removeFavorite(roomId) : addFavorite(roomId));
            setIds((current) => {
                const next = new Set(current);
                if (remove) next.delete(roomId);
                else next.add(roomId);
                return next;
            });
        } catch (err) {
            setError(isMissingEndpoint(err) ? "Les favoris ne sont pas encore disponibles sur le serveur." : apiErrorMessage(err));
        }
    }, [ids]);

    return { has: (roomId: number) => ids.has(roomId), toggle, error };
}
