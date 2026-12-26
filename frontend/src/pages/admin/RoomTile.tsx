import type { ReactNode } from "react";

interface RoomTileProps {
    name: string;
    detail: string;
    capacity: number | string;
    className?: string;
    children?: ReactNode;
}

/** Carte d'une salle, avec son nombre de places en grand. */
export default function RoomTile({ name, detail, capacity, className = "", children }: RoomTileProps) {
    return (
        <article className={`card admin-card ${className}`}>
            <div className="room-tile-head">
                <div>
                    <h3 className="subheading">{name}</h3>
                    <p className="muted">{detail}</p>
                </div>
                <p className="room-tile-seats"><strong>{capacity}</strong><span>places</span></p>
            </div>
            {children}
        </article>
    );
}
