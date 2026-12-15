import api from "./axios";

export type Room = {
    id: number;
    name: string;
    capacity: number;
    buildingName: string;
};

export async function findAvailableRooms(start: string, end: string): Promise<Room[]> {
    const { data } = await api.get<Room[]>("/rooms", { params: { start, end } });
    return data;
}
