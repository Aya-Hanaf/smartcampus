import api from "./axios";

/** SC-64 : notifications dans l'application (icône cloche). */
export type NotificationType =
    | "BOOKING_CONFIRMED"
    | "BOOKING_REMINDER"
    | "BOOKING_CANCELLED_BY_ADMIN"
    | "BOOKING_REFUSED_BY_ADMIN"
    | "BOOKING_RELEASED"
    | "BOOKING_SERIES_CREATED";

export type AppNotification = {
    id: number;
    type: NotificationType;
    title: string;
    message: string;
    bookingId: number | null;
    read: boolean;
    createdAt: string;
};

export type NotificationList = {
    unreadCount: number;
    notifications: AppNotification[];
};

export async function getMyNotifications(): Promise<NotificationList> {
    const { data } = await api.get<NotificationList>("/notifications/me");
    return data;
}

/** Marque les notifications données comme lues ; sans ids, toutes sont marquées comme lues. */
export async function markNotificationsRead(ids?: number[]): Promise<NotificationList> {
    const { data } = await api.patch<NotificationList>("/notifications/me", ids ? { ids } : undefined);
    return data;
}