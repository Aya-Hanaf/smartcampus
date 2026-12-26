import axios from "axios";

/**
 * Transforme une erreur de l'API en message compréhensible.
 * Ordre : serveur injoignable, puis message renvoyé par l'API, puis message prévu pour le code HTTP.
 */
export function apiErrorMessage(err: unknown, messagesByStatus: Record<number, string> = {}): string {
    if (axios.isAxiosError(err)) {
        if (!err.response) {
            return "Impossible de joindre le serveur. Réessayez dans un instant.";
        }
        if (isMissingEndpoint(err) && !messagesByStatus[err.response.status]) return NOT_ON_BACKEND;

        const apiMessage = (err.response.data as { message?: string } | undefined)?.message;
        if (apiMessage) return apiMessage;

        const byStatus = messagesByStatus[err.response.status];
        if (byStatus) return byStatus;
    }
    return "Une erreur inattendue est survenue. Réessayez.";
}

/** Code d'erreur métier renvoyé par l'API (ex. "EMAIL_NOT_VERIFIED"), s'il y en a un. */
export function apiErrorCode(err: unknown): string | undefined {
    if (axios.isAxiosError(err)) {
        return (err.response?.data as { code?: string } | undefined)?.code;
    }
    return undefined;
}

export const NOT_ON_BACKEND = "Cette fonction n’est pas encore disponible sur le serveur.";

/** Vrai si la route n'existe pas (encore) côté backend. */
export function isMissingEndpoint(err: unknown): boolean {
    if (!axios.isAxiosError(err) || !err.response) return false;
    // un 404 métier ("Salle introuvable.") contient toujours un message
    const message = (err.response.data as { message?: string } | undefined)?.message;
    return err.response.status === 405 || (err.response.status === 404 && !message);
}
