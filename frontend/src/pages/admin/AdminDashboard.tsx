import { getOccupation, type Occupation } from "../../api/admin";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";

const MAX_BAR_HEIGHT = 200;

export default function AdminDashboard() {
    const { result } = useApiData(getOccupation);
    return (
        <>
            <h1 className="title title-center">Le campus en ce moment</h1>
            <ApiState result={result} />
            {result.status === "ready" && <OccupationView data={result.data} />}
        </>
    );
}

function OccupationView({ data }: { data: Occupation }) {
    const rooms = [...data.utilization].sort((a, b) => b.bookings - a.bookings);
    const max = Math.max(1, ...rooms.map((room) => room.bookings));
    const stats = [
        { value: data.roomCount, label: "salles" },
        { value: data.activeBookings, label: "réservations actives" },
        { value: data.pendingRequests, label: "demandes en attente" },
    ];
    return (
        <>
            <section className="cards stats" aria-label="Chiffres">
                {stats.map(({ value, label }) => (
                    <article className="card stat" key={label}><strong>{value}</strong><span>{label}</span></article>
                ))}
            </section>
            <section className="card chart-card" aria-label="Réservations par salle">
                <h2 className="heading">Réservations par salle</h2>
                <div className="chart-scroll" tabIndex={0} role="group" aria-label="Graphique">
                    <div className="chart">
                        {rooms.map((room) => (
                            <div className="chart-column" key={room.roomId}>
                                <p className="chart-value">{room.bookings}</p>
                                <div className="chart-bar" style={{ height: (room.bookings / max) * MAX_BAR_HEIGHT }} />
                                <p className="chart-name">{room.roomName}</p>
                            </div>
                        ))}
                    </div>
                </div>
            </section>
        </>
    );
}
