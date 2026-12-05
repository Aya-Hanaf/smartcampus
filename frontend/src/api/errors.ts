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
        const apiMessage = (err.response.data as { message?: string } | undefined)?.message;
        if (apiMessage) return apiMessage;

        const byStatus = messagesByStatus[err.response.status];
        if (byStatus) return byStatus;
    }
    return "Une erreur inattendue est survenue. Réessayez.";
}