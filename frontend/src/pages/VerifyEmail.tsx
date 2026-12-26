import { useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { verifyEmail } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import AuthLayout from "../components/AuthLayout";

type Status = "loading" | "success" | "error";

/** SC-30 : page ouverte depuis le lien de confirmation reçu par e-mail (/verify-email?token=...). */
export default function VerifyEmail() {
    const [searchParams] = useSearchParams();
    const token = searchParams.get("token");

    const [status, setStatus] = useState<Status>(token ? "loading" : "error");
    const [message, setMessage] = useState(token ? "" : "Lien incomplet. Utilisez le lien reçu par e-mail.");
    // le lien est à usage unique : on n'appelle l'API qu'une fois, même si React relance l'effet en développement
    const started = useRef(false);

    useEffect(() => {
        if (!token || started.current) return;
        started.current = true;

        verifyEmail(token)
            .then(() => setStatus("success"))
            .catch((err) => {
                setStatus("error");
                setMessage(apiErrorMessage(err, {
                    400: "Ce lien de confirmation est invalide ou a expiré.",
                }));
            });
    }, [token]);

    const texts = {
        loading: { title: "Encore un instant", lead: "Nous confirmons votre adresse e-mail." },
        success: { title: "Bienvenue sur le campus", lead: "Votre compte est prêt. Vous pouvez réserver votre première salle." },
        error: { title: "Ce lien ne marche plus", lead: "Connectez-vous pour recevoir un nouveau lien de confirmation." },
    }[status];

    return (
        <AuthLayout title={texts.title} lead={texts.lead}>
            <section className="auth-card" aria-live="polite">
                {status === "loading" && <p className="muted">Confirmation en cours…</p>}
                {status === "success" && (
                    <>
                        <svg aria-hidden="true" width="64" height="64" viewBox="0 0 64 64" fill="none">
                            <circle cx="32" cy="32" r="32" fill="#1f66ea" />
                            <path d="M20 33l8.5 8.5L45 25" stroke="#ffffff" strokeWidth="4.5" strokeLinecap="round" strokeLinejoin="round" />
                        </svg>
                        <h2 className="heading">Adresse confirmée</h2>
                        <p className="muted">Votre e-mail de l’école est confirmé.</p>
                    </>
                )}
                {status === "error" && (
                    <>
                        <h2 className="heading">Confirmation impossible</h2>
                        <p className="alert alert-error" role="alert">{message}</p>
                    </>
                )}
                {status !== "loading" && <Link to="/login" className="btn btn-wide">Se connecter</Link>}
            </section>
        </AuthLayout>
    );
}
