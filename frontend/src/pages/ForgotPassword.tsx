import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { forgotPassword } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import EmailInput from "../components/EmailInput";
import AuthLayout from "../components/AuthLayout";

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
        <AuthLayout title="Un oubli, ça arrive"
                    lead="Indiquez votre e-mail de l’école. Vous recevrez un lien pour choisir un nouveau mot de passe.">
            <form className="auth-card" onSubmit={handleSubmit} noValidate>
                <h2 className="heading">Mot de passe oublié</h2>
                {sent ? (
                    // même message que le compte existe ou non : on ne révèle pas quels e-mails sont inscrits
                    <p className="alert alert-success" role="status">
                        Si un compte existe pour cette adresse, un e-mail vient d’être envoyé.
                        Pensez à vérifier vos courriers indésirables.
                    </p>
                ) : (
                    <>
                        <EmailInput value={email} onChange={setEmail} disabled={loading} />
                        <button type="submit" className="btn btn-wide" disabled={loading}>
                            {loading ? "Envoi…" : "Envoyer le lien"}
                        </button>
                        {error && <p className="alert alert-error" role="alert">{error}</p>}
                    </>
                )}
                <p className="auth-footer"><Link to="/login">Retour à la connexion</Link></p>
            </form>
        </AuthLayout>
    );
}
