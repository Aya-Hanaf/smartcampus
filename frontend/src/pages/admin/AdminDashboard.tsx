import { useCallback, useState } from "react";
import { getOccupation, getOccupationCsv, type OccupationPeriod } from "../../api/admin";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";
import { dateValue } from "../../utils/dates";

const percentFormat = new Intl.NumberFormat("fr-FR", { style: "percent", maximumFractionDigits: 2 });

function formatRate(percent: number | null) {
    return percent === null ? "Non applicable" : percentFormat.format(percent / 100);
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
            <form className="card row" onSubmit={(event) => {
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
    return (
        <div className="stack">
            <p className="muted">
                Temps réservé et confirmé, rapporté aux horaires nominaux : du lundi au samedi,
                de 8 h à 19 h. Les fermetures temporaires ne sont pas déduites.
            </p>
            <div className="row">
                <button className="btn btn-line" type="button" disabled={exporting} onClick={() => void downloadCsv()}>
                    {exporting ? "Téléchargement…" : "Télécharger le CSV"}
                </button>
                <p><strong>{report.noShows}</strong> réservation(s) non honorée(s)</p>
            </div>
            {exportError && <p className="alert alert-error" role="alert">Impossible de télécharger le CSV. Réessayez.</p>}
            <section className="card">
                <h2 className="heading">Par bâtiment</h2>
                {report.buildings.length === 0 ? <p>Aucun bâtiment dans le catalogue.</p> : (
                    <ul>{report.buildings.map((building) => (
                        <li key={building.buildingId}>{building.buildingName} : {formatRate(building.rate.percent)}</li>
                    ))}</ul>
                )}
            </section>
            <section className="card">
                <h2 className="heading">Par salle</h2>
                {report.rooms.length === 0 ? <p>Aucune salle dans le catalogue.</p> : (
                    <ul>{report.rooms.map((room) => (
                        <li key={room.roomId}>
                            {room.roomName} ({room.buildingName}){room.active ? "" : " — désactivée"} : {formatRate(room.rate.percent)}
                        </li>
                    ))}</ul>
                )}
            </section>
            <section className="card">
                <h2 className="heading">Les 5 salles les plus demandées</h2>
                <p className="muted">Demandes non annulées, selon la date de début de la réservation.</p>
                {report.topRooms.length === 0 ? <p>Aucune demande sur cette période.</p> : (
                    <ol>{report.topRooms.map((room) => (
                        <li key={room.roomId}>{room.roomName} ({room.buildingName}) — {room.requests} demande(s)</li>
                    ))}</ol>
                )}
            </section>
        </div>
    );
}
