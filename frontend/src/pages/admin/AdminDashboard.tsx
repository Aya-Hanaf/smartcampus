import { useCallback, useState } from "react";
import { getOccupation, getOccupationCsv, type Occupation, type OccupationPeriod } from "../../api/admin";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";
import { dateValue } from "../../utils/dates";

const MAX_BAR_HEIGHT = 200;
const percentFormat = new Intl.NumberFormat("fr-FR", { style: "percent", maximumFractionDigits: 2 });

function formatRate(percent: number | null) {
    return percent === null ? "Non applicable" : percentFormat.format(percent / 100);
}

/** Taux de toutes les salles réunies. */
function overallRate(rooms: Occupation["rooms"]): number | null {
    const booked = rooms.reduce((total, room) => total + room.rate.bookedMinutes, 0);
    const nominal = rooms.reduce((total, room) => total + room.rate.nominalMinutes, 0);
    return nominal === 0 ? null : (booked / nominal) * 100;
}

function defaultPeriod(): OccupationPeriod {
    const today = new Date();
    const firstDay = new Date(today);
    firstDay.setDate(today.getDate() - 29);
    return { from: dateValue(firstDay), to: dateValue(today) };
}

export default function AdminDashboard() {
    const [period, setPeriod] = useState(defaultPeriod);
    const [draft, setDraft] = useState(period);

    return (
        <>
            <h1 className="title title-center">Taux d’occupation des salles</h1>
            <form className="card period-form" aria-label="Période" onSubmit={(event) => {
                event.preventDefault();
                setPeriod(draft);
            }}>
                <label className="field">Du
                    <input className="input" type="date" required value={draft.from} max={draft.to}
                           onChange={(event) => setDraft({ ...draft, from: event.target.value })} />
                </label>
                <label className="field">Au
                    <input className="input" type="date" required value={draft.to} min={draft.from}
                           onChange={(event) => setDraft({ ...draft, to: event.target.value })} />
                </label>
                <button className="btn" type="submit">Afficher</button>
            </form>
            <OccupationReport key={`${period.from}:${period.to}`} {...period} />
        </>
    );
}

function OccupationReport({ from, to }: OccupationPeriod) {
    const loadReport = useCallback(() => getOccupation({ from, to }), [from, to]);
    const { result } = useApiData(loadReport);
    const [exporting, setExporting] = useState(false);
    const [exportError, setExportError] = useState(false);

    async function downloadCsv() {
        setExporting(true);
        setExportError(false);
        try {
            const blob = await getOccupationCsv({ from, to });
            const url = URL.createObjectURL(blob);
            const link = document.createElement("a");
            link.href = url;
            link.download = `occupation-${from}-${to}.csv`;
            document.body.appendChild(link);
            link.click();
            link.remove();
            window.setTimeout(() => URL.revokeObjectURL(url), 1000);
        } catch {
            setExportError(true);
        } finally {
            setExporting(false);
        }
    }

    if (result.status !== "ready") return <ApiState result={result} />;

    const report = result.data;
    const rooms = [...report.rooms].sort((a, b) => (b.rate.percent ?? 0) - (a.rate.percent ?? 0));
    const highest = Math.max(0.01, ...rooms.map((room) => room.rate.percent ?? 0));
    const stats = [
        { value: formatRate(overallRate(rooms)), label: "d’occupation, toutes salles" },
        { value: rooms.reduce((total, room) => total + room.requests, 0), label: "demandes de réservation" },
        { value: report.noShows, label: "réservations non honorées" },
    ];

    return (
        <>
            <section className="cards stats" aria-label="Chiffres">
                {stats.map(({ value, label }) => (
                    <article className="card stat" key={label}><strong>{value}</strong><span>{label}</span></article>
                ))}
            </section>

            <section className="card chart-card" aria-label="Taux par salle">
                <div className="chart-head">
                    <h2 className="heading">Par salle</h2>
                    <button className="btn btn-line" type="button" disabled={exporting} onClick={() => void downloadCsv()}>
                        {exporting ? "Téléchargement…" : "Télécharger le CSV"}
                    </button>
                </div>
                {exportError && <p className="alert alert-error" role="alert">Impossible de télécharger le CSV. Réessayez.</p>}
                {rooms.length === 0 ? <p className="muted">Aucune salle dans le catalogue.</p> : (
                    <div className="chart-scroll" tabIndex={0} role="group" aria-label="Graphique">
                        <div className="chart">
                            {rooms.map((room) => (
                                <div className="chart-column" key={room.roomId}>
                                    <p className="chart-value">{formatRate(room.rate.percent)}</p>
                                    <div className="chart-bar" style={{ height: ((room.rate.percent ?? 0) / highest) * MAX_BAR_HEIGHT }} />
                                    <p className="chart-name">{room.roomName}</p>
                                    <p className="muted small">{room.active ? room.buildingName : "Désactivée"}</p>
                                </div>
                            ))}
                        </div>
                    </div>
                )}
            </section>

            <section className="admin-group" aria-label="Taux par bâtiment">
                <h2 className="heading">Par bâtiment</h2>
                {report.buildings.length === 0 && <p className="muted">Aucun bâtiment dans le catalogue.</p>}
                <div className="cards">
                    {report.buildings.map((building) => (
                        <article className="card" key={building.buildingId}>
                            <h3 className="subheading">{building.buildingName}</h3>
                            <p className="big building-rate">{formatRate(building.rate.percent)}</p>
                            <div className="meter" aria-hidden="true"><div style={{ width: `${building.rate.percent ?? 0}%` }} /></div>
                        </article>
                    ))}
                </div>
            </section>

            <section className="admin-group" aria-label="Salles les plus demandées">
                <h2 className="heading">Les salles les plus demandées</h2>
                <p className="muted">Demandes non annulées, selon la date de début de la réservation.</p>
                {report.topRooms.length === 0
                    ? <div className="card state"><p className="muted">Aucune demande sur cette période.</p></div>
                    : (
                        <div className="cards top-rooms">
                            {report.topRooms.map((room) => (
                                <article className="card" key={room.roomId}>
                                    <p className="big">{room.requests}</p>
                                    <p className="muted small">{room.requests > 1 ? "demandes" : "demande"}</p>
                                    <h3 className="subheading">{room.roomName}</h3>
                                    <p className="muted small">{room.buildingName}</p>
                                </article>
                            ))}
                        </div>
                    )}
            </section>

            <p className="muted small occupation-note">
                Taux : temps réservé et confirmé, rapporté aux horaires d’ouverture, du lundi au samedi de 8 h à 19 h.
                Les fermetures temporaires ne sont pas déduites.
            </p>
        </>
    );
}
