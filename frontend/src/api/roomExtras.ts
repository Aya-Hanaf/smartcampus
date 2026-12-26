import api from "./axios";

/* Les routes de favoris (SC-61) restent distinctes des signalements (SC-60). */

/** SC-61 : identifiants de mes salles favorites. */
export async function getFavoriteIds(): Promise<number[]> {
    const { data } = await api.get<{ id: number }[]>("/users/me/favorites");
    return data.map((room) => room.id);
}

export async function addFavorite(roomId: number): Promise<void> {
    await api.post("/users/me/favorites", { roomId });
}

export async function removeFavorite(roomId: number): Promise<void> {
    await api.delete(`/users/me/favorites/${roomId}`);
}

/** SC-60 : signaler un problème dans une salle. */
export async function reportProblem(roomId: number, description: string): Promise<void> {
    await api.post(`/rooms/${roomId}/issues`, { description });
}

export type IssueStatus = "OPEN" | "IN_PROGRESS" | "RESOLVED";

export const ISSUE_STATUS_LABELS: Record<IssueStatus, string> = {
    OPEN: "Ouvert",
    IN_PROGRESS: "En cours",
    RESOLVED: "Résolu",
};

export interface RoomIssue {
    id: number;
    description: string;
    createdAt: string;
    status: IssueStatus;
}

export async function getRoomIssues(roomId: number): Promise<RoomIssue[]> {
    const { data } = await api.get<RoomIssue[]>(`/rooms/${roomId}/issues`);
    return data;
}
