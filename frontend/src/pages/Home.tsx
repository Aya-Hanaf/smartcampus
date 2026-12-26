import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { getMyBookings, type Booking } from "../api/bookings";
import { relativeDayText, timeText } from "../utils/dates";
import { upcomingBookings } from "../utils/bookings";
import "./Home.css";

export default function Home() {
    const [next, setNext] = useState<Booking | null>(null);

    useEffect(() => {
        let active = true;
        getMyBookings()
            .then((bookings) => {
                if (active) setNext(upcomingBookings(bookings, Date.now())[0] ?? null);
            })
            .catch(() => {
                // l'accueil reste utilisable sans cette information
            });
        return () => { active = false; };
    }, []);

    return (
        <main className="wrap home">
            <h1 className="title">Besoin d’une salle ?</h1>
            <p className="lead">Trouvez une salle libre, réservez-la et gérez vos créneaux ici.</p>
            <Link to="/rooms" className="btn">Trouver une salle</Link>
            {next && (
                <section className="card home-next" aria-label="Prochaine réservation">
                    <div>
                        <h2>Votre prochaine réservation</h2>
                        <p className="subheading">{next.roomName}</p>
                        <p className="muted">
                            {relativeDayText(next.start)}, {timeText(next.start)} à {timeText(next.end)}, {next.buildingName}
                        </p>
                    </div>
                    <Link to="/bookings" className="btn btn-line">Voir mes réservations</Link>
                </section>
            )}
        </main>
    );
}
