import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { forgotPassword } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import EmailInput from "../components/EmailInput";
import "./Login.css";

/** SC-31 : demander un lien de réinitialisation du mot de passe. */
export default function ForgotPassword() {
    const [email, setEmail] = useState("");
    const [sent, setSent] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [loading, setLoading] = useState(false);

    async function handleSubmit(e: FormEvent<HTMLFormElement>) {
        e.preventDefault();
        setError(null);

        if (!email.trim()) {
            setError("Veuillez saisir votre e-mail.");
            return;
        }

        setLoading(true);
        try {
            await forgotPassword(email.trim().toLowerCase());
            setSent(true);
        } catch (err) {
            setError(apiErrorMessage(err, { 400: "Veuillez saisir un e-mail valide." }));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="login-page">
            <form className="login-card" onSubmit={handleSubmit} noValidate>
                <h1>Mot de passe oublié</h1>
                <p className="login-subtitle">Recevez un lien pour choisir un nouveau mot de passe</p>

                {sent ? (
                    // même message que le compte existe ou non : on ne révèle pas quels e-mails sont inscrits
                    <div className="login-success" role="status">
                        Si un compte existe pour cette adresse, un e-mail avec un lien de réinitialisation
                        vient d’être envoyé. Pensez à vérifier vos courriers indésirables.
                    </div>
                ) : (
                    <>
                        {error && <div className="login-error" role="alert">{error}</div>}
                        <EmailInput value={email} onChange={setEmail} disabled={loading} />
                        <button type="submit" className="login-button" disabled={loading}>
                            {loading ? "Envoi…" : "Envoyer le lien"}
                        </button>
                    </>
                )}

                <p className="login-footer">
                    <Link to="/login" className="login-link">← Retour à la connexion</Link>
                </p>
            </form>
        </div>
    );
}