import { useCallback, useEffect, useState } from "react";
import { apiErrorMessage, isMissingEndpoint } from "../api/errors";

type Result<T> =
    | { status: "loading" }
    | { status: "missing" }                    // la route n'existe pas encore sur le serveur
    | { status: "error"; message: string }
    | { status: "ready"; data: T };

/** Charge des données de l'API. `fetcher` doit être une fonction stable (déclarée hors du composant). */
export function useApiData<T>(fetcher: () => Promise<T>) {
    const [result, setResult] = useState<Result<T>>({ status: "loading" });

    const load = useCallback(async (): Promise<Result<T>> => {
        try {
            return { status: "ready", data: await fetcher() };
        } catch (err) {
            return isMissingEndpoint(err) ? { status: "missing" } : { status: "error", message: apiErrorMessage(err) };
        }
    }, [fetcher]);

    useEffect(() => {
        let active = true;
        void load().then((next) => { if (active) setResult(next); });
        return () => { active = false; };
    }, [load]);

    const reload = useCallback(async () => setResult(await load()), [load]);
    return { result, reload };
}
