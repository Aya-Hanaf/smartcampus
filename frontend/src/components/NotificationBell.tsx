import { useCallback, useEffect, useRef, useState } from "react";
import { getMyNotifications, markNotificationsRead, type AppNotification } from "../api/notifications";
import "./NotificationBell.css";

/** Toutes les 30 secondes, la cloche vérifie s'il y a de nouvelles notifications. */
const REFRESH_INTERVAL_MS = 30_000;

const ICONS: Record<AppNotification["type"], string> = {
    BOOKING_CONFIRMED: "✅",
    BOOKING_REMINDER: "⏰",
    BOOKING_CANCELLED_BY_ADMIN: "❌",
    BOOKING_REFUSED_BY_ADMIN: "🚫",
    BOOKING_RELEASED: "🔓",
    BOOKING_SERIES_CREATED: "📅",
};

function formatDate(iso: string): string {
    return new Date(iso).toLocaleString("fr-FR", {
        day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit",
    });
}

/**
 * SC-64 : icône cloche avec le nombre de notifications non lues (critère 1).
 * Un clic ouvre la liste ; on peut marquer une notification ou toutes comme lues (critère 2).
 */
export default function NotificationBell() {
    const [open, setOpen] = useState(false);
    const [unreadCount, setUnreadCount] = useState(0);
    const [notifications, setNotifications] = useState<AppNotification[]>([]);
    const [error, setError] = useState(false);
    const containerRef = useRef<HTMLDivElement>(null);

    const refresh = useCallback(async () => {
        try {
            const list = await getMyNotifications();
            setUnreadCount(list.unreadCount);
            setNotifications(list.notifications);
            setError(false);
        } catch {
            setError(true);
        }
    }, []);

    // chargement au démarrage, puis toutes les 30 secondes
    useEffect(() => {
        const first = window.setTimeout(refresh, 0);
        const timer = window.setInterval(refresh, REFRESH_INTERVAL_MS);
        return () => {
            window.clearTimeout(first);
            window.clearInterval(timer);
        };
    }, [refresh]);

    // fermer la liste si on clique ailleurs ou si on appuie sur Échap
    useEffect(() => {
        if (!open) return;
        const onClick = (event: MouseEvent) => {
            if (containerRef.current && !containerRef.current.contains(event.target as Node)) setOpen(false);
        };
        const onKey = (event: KeyboardEvent) => {
            if (event.key === "Escape") setOpen(false);
        };
        document.addEventListener("mousedown", onClick);
        document.addEventListener("keydown", onKey);
        return () => {
            document.removeEventListener("mousedown", onClick);
            document.removeEventListener("keydown", onKey);
        };
    }, [open]);

    const toggle = () => {
        if (!open) void refresh();
        setOpen(!open);
    };

    const markAsRead = async (ids?: number[]) => {
        try {
            const list = await markNotificationsRead(ids);
            setUnreadCount(list.unreadCount);
            setNotifications(list.notifications);
        } catch {
            setError(true);
        }
    };

    const badge = unreadCount > 99 ? "99+" : String(unreadCount);

    return (
        <div className="notif" ref={containerRef}>
            <button
                type="button"
                className="notif-bell"
                onClick={toggle}
                aria-haspopup="true"
                aria-expanded={open}
                aria-label={unreadCount > 0 ? `Notifications : ${unreadCount} non lue(s)` : "Notifications"}
            >
                <svg viewBox="0 0 24 24" width="22" height="22" aria-hidden="true">
                    <path
                        fill="currentColor"
                        d="M12 22a2.5 2.5 0 0 0 2.45-2h-4.9A2.5 2.5 0 0 0 12 22Zm7-6V11a7 7 0 0 0-5.5-6.84V3.5a1.5 1.5 0 0 0-3 0v.66A7 7 0 0 0 5 11v5l-2 2v1h18v-1l-2-2Z"
                    />
                </svg>
                {unreadCount > 0 && <span className="notif-badge">{badge}</span>}
            </button>

            {open && (
                <div className="notif-panel" role="dialog" aria-label="Mes notifications">
                    <div className="notif-header">
                        <strong>Notifications</strong>
                        {unreadCount > 0 && (
                            <button type="button" className="notif-mark-all" onClick={() => markAsRead()}>
                                Tout marquer comme lu
                            </button>
                        )}
                    </div>

                    {error && <p className="notif-empty">Impossible de charger les notifications.</p>}
                    {!error && notifications.length === 0 && (
                        <p className="notif-empty">Aucune notification pour le moment.</p>
                    )}

                    <ul className="notif-list">
                        {notifications.map((notification) => (
                            <li key={notification.id} className={notification.read ? "notif-item" : "notif-item unread"}>
                                <span className="notif-icon" aria-hidden="true">{ICONS[notification.type]}</span>
                                <div className="notif-body">
                                    <p className="notif-title">{notification.title}</p>
                                    <p className="notif-message">{notification.message}</p>
                                    <p className="notif-date">{formatDate(notification.createdAt)}</p>
                                </div>
                                {!notification.read && (
                                    <button
                                        type="button"
                                        className="notif-read-btn"
                                        onClick={() => markAsRead([notification.id])}
                                        aria-label={`Marquer « ${notification.title} » comme lue`}
                                        title="Marquer comme lue"
                                    >
                                        ✓
                                    </button>
                                )}
                            </li>
                        ))}
                    </ul>
                </div>
            )}
        </div>
    );
}