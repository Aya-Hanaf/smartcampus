import { useEffect, useState } from "react";
import { apiErrorMessage } from "../api/errors";
import { getRoomSchedule, type RoomSchedule } from "../api/rooms";
import "./RoomWeeklySchedule.css";

const dayFormatter = new Intl.DateTimeFormat("fr-FR", {
    weekday: "long", day: "numeric", month: "short", timeZone: "UTC",
});
const weekFormatter = new Intl.DateTimeFormat("fr-FR", {
    day: "numeric", month: "long", year: "numeric", timeZone: "UTC",
});

type ScheduleState =
    | { status: "loading" }
    | { status: "success"; schedule: RoomSchedule }
    | { status: "error"; message: string };

function shiftDate(date: string, days: number): string {
    const result = new Date(date);
    result.setUTCDate(result.getUTCDate() + days);
    return result.toISOString().split("T")[0];
}

export default function RoomWeeklySchedule({ roomId }: { roomId: number }) {
    const [requestedWeek, setRequestedWeek] = useState<string>();
    const [state, setState] = useState<ScheduleState>({ status: "loading" });
    const weekStart = state.status === "success" ? state.schedule.weekStart : requestedWeek;

    useEffect(() => {
        const controller = new AbortController();
        const { signal } = controller;
        async function loadSchedule() {
            try {
                const schedule = await getRoomSchedule(roomId, requestedWeek, signal);
                if (!signal.aborted) setState({ status: "success", schedule });
            } catch (error) {
                if (!signal.aborted) setState({ status: "error", message: apiErrorMessage(error) });
            }
        }
        void loadSchedule();
        return () => controller.abort();
    }, [roomId, requestedWeek]);

    function changeWeek(days: number) {
        if (!weekStart) return;
        setState({ status: "loading" });
        setRequestedWeek(shiftDate(weekStart, days));
    }

    return (
        <section className="card room-schedule" aria-labelledby="room-schedule-title">
            <h2 id="room-schedule-title" className="heading">Planning hebdomadaire</h2>
            <p className="muted">De 8 h à 19 h (heure locale du campus)</p>
            <div className="room-schedule-navigation">
                <button type="button" className="btn btn-line" onClick={() => changeWeek(-7)} disabled={!weekStart}>Semaine précédente</button>
                <p role="status">
                    {weekStart && weekFormatter.formatRange(new Date(weekStart), new Date(shiftDate(weekStart, 6)))}
                    {state.status === "loading" && <span>Chargement du planning…</span>}
                </p>
                <button type="button" className="btn btn-line" onClick={() => changeWeek(7)} disabled={!weekStart}>Semaine suivante</button>
            </div>
            {state.status === "error" && <p className="alert alert-error" role="alert">{state.message}</p>}
            {state.status === "success" && (
                <div className="room-schedule-scroll" role="region" aria-label="Créneaux de la semaine" tabIndex={0}>
                    <div className="room-schedule-days">
                        {state.schedule.days.map((day) => (
                            <div key={day.date} className="room-schedule-day">
                                <h3><time dateTime={day.date}>{dayFormatter.format(new Date(day.date))}</time></h3>
                                <ul>
                                    {day.slots.map((slot) => (
                                        <li key={`${slot.start}-${slot.end}`} className={slot.occupied ? "is-occupied" : "is-free"}>
                                            <strong>{slot.start.slice(0, 5)} – {slot.end.slice(0, 5)}</strong>
                                            <span>{slot.occupied ? "Occupé" : "Libre"}</span>
                                            {slot.bookedBy && <span>{slot.bookedBy}</span>}
                                        </li>
                                    ))}
                                </ul>
                            </div>
                        ))}
                    </div>
                </div>
            )}
        </section>
    );
}
