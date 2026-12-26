import api from "./axios";

/* Routes attendues par les pages (SC-60, SC-61) ; elles n'existent pas encore sur le backend. */

/** SC-61 : identifiants de mes salles favorites. */
export async function getFavoriteIds(): Promise<number[]> {
    const { data } = await api.get<{ id: number }[]>("/users/me/favorites");
    return data.map((room) => room.id);
}

export async function addFavorite(roomId: number): Promise<void> {
    await api.put(`/users/me/favorites/${roomId}`);
}

export async function removeFavorite(roomId: number): Promise<void> {
    await api.delete(`/users/me/favorites/${roomId}`);
}

/** SC-60 : signaler un problème dans une salle. */
export async function reportProblem(roomId: number, description: string): Promise<void> {
    await api.post(`/rooms/${roomId}/issues`, { description });
}
