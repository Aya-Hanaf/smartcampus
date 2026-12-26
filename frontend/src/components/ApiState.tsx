interface ApiStateProps {
    result: { status: "loading" } | { status: "missing" } | { status: "error"; message: string } | { status: "ready" };
}

/** Chargement, erreur, ou fonction pas encore disponible sur le serveur. */
export default function ApiState({ result }: ApiStateProps) {
    if (result.status === "ready") return null;
    if (result.status === "error") {
        return <p className="alert alert-error" role="alert" style={{ marginTop: 32 }}>{result.message}</p>;
    }
    return (
        <div className="card state" role="status">
            {result.status === "loading" ? <p className="muted">Chargement…</p> : (
                <>
                    <p className="subheading">Pas encore disponible</p>
                    <p className="muted">Cette page fonctionnera dès que le serveur proposera cette fonction.</p>
                </>
            )}
        </div>
    );
}
