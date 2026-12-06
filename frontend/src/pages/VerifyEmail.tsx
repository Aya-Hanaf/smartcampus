import { useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { verifyEmail } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import "./Login.css";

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

    return (
        <div className="login-page">
            <div className="login-card">
                <h1>Confirmation</h1>

                {status === "loading" && (
                    <p className="login-subtitle">Confirmation de votre adresse e-mail…</p>
                )}
                {status === "success" && (
                    <div className="login-success" role="status">
                        Adresse e-mail confirmée. Vous pouvez maintenant vous connecter.
                    </div>
                )}
                {status === "error" && (
                    <div className="login-error" role="alert">
                        {message} Connectez-vous pour recevoir un nouveau lien.
                    </div>
                )}

                <p className="login-footer">
                    <Link to="/login" className="login-link">Aller à la connexion</Link>
                </p>
            </div>
        </div>
    );
}