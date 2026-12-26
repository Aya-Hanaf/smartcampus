import api from "./axios";
import type { SessionUser } from "./auth";

/** SC-54 : profil de l'utilisateur connecté. */
export async function getProfile(): Promise<SessionUser> {
    const { data } = await api.get<SessionUser>("/users/me");
    return data;
}

export async function updateProfile(fullName: string): Promise<SessionUser> {
    const { data } = await api.put<SessionUser>("/users/me", { fullName });
    return data;
}

/** SC-46 : rappel une heure avant chaque réservation. */
export async function getReminders(): Promise<boolean> {
    const { data } = await api.get<{ bookingReminders: boolean }>("/users/me/preferences");
    return data.bookingReminders;
}

export async function setReminders(bookingReminders: boolean): Promise<boolean> {
    const { data } = await api.put<{ bookingReminders: boolean }>("/users/me/preferences", { bookingReminders });
    return data.bookingReminders;
}

/** SC-53 : toutes les sessions sont ensuite fermées par le serveur, il faut se reconnecter. */
export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
    await api.put("/auth/password", { currentPassword, newPassword });
}
