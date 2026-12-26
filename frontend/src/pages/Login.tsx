import { useState, type FormEvent } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { isAuthenticated, login, resendConfirmation } from "../api/auth";
import { apiErrorCode, apiErrorMessage } from "../api/errors";
import EmailInput from "../components/EmailInput";
import PasswordInput from "../components/PasswordInput";
import AuthLayout from "../components/AuthLayout";

export default function Login() {
    const navigate = useNavigate();
    const location = useLocation();
    // message transmis par les pages Créer un compte / Nouveau mot de passe
    const state = location.state as { message?: string; from?: string } | null;
    // après connexion : la page demandée au départ, sinon la recherche des salles
    const destination = state?.from ?? "/rooms";

    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>(state?.message ?? null);
    const [loading, setLoading] = useState(false);
    // SC-30 : e-mail du compte pas encore confirmé, pour proposer de renvoyer le lien
    const [unverifiedEmail, setUnverifiedEmail] = useState<string | null>(null);

    // Déjà connecté : pas besoin de revoir la page de connexion
    if (isAuthenticated()) {
        return <Navigate to={destination} replace />;
    }

    async function handleSubmit(e: FormEvent<HTMLFormElement>) {
        e.preventDefault();
        setError(null);
        setInfo(null);
        setUnverifiedEmail(null);

        if (!email.trim() || !password) {
            setError("Veuillez saisir votre e-mail et votre mot de passe.");
            return;
        }

        setLoading(true);
        try {
            await login(email.trim(), password);
            navigate(destination, { replace: true });
        } catch (err) {
            if (apiErrorCode(err) === "EMAIL_NOT_VERIFIED") {
                setUnverifiedEmail(email.trim());
            }
            setError(apiErrorMessage(err, {
                400: "Veuillez saisir un e-mail valide et un mot de passe.",
                401: "E-mail ou mot de passe incorrect.",
                403: "Ce compte est désactivé. Contactez l’administration.",
                423: "Compte temporairement verrouillé. Réessayez dans quelques minutes.",
            }));
            setPassword("");
        } finally {
            setLoading(false);
        }
    }

    async function handleResend() {
        if (!unverifiedEmail) return;
        setLoading(true);
        try {
            await resendConfirmation(unverifiedEmail);
            setError(null);
            setUnverifiedEmail(null);
            setInfo("Un nouveau lien de confirmation vient de vous être envoyé.");
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setLoading(false);
        }
    }

    return (
        <AuthLayout title="Votre salle, réservée en un clic"
                    lead="Voyez les salles libres du campus, choisissez un créneau et retrouvez toutes vos réservations au même endroit."
                    action={{ to: "/register", label: "Créer un compte" }}>
            <form className="auth-card" onSubmit={handleSubmit} noValidate>
                <h2 className="heading">Se connecter</h2>
                {info && !error && <p className="alert alert-success" role="status">{info}</p>}

                <EmailInput value={email} onChange={setEmail} disabled={loading} />
                <PasswordInput id="password" label="Mot de passe" value={password} onChange={setPassword}
                               autoComplete="current-password" disabled={loading} />
                <Link to="/forgot-password" className="auth-forgot">Mot de passe oublié ?</Link>

                <button type="submit" className="btn btn-wide" disabled={loading}>
                    {loading ? "Connexion…" : "Se connecter"}
                </button>
                {error && (
                    <div className="alert alert-error" role="alert">
                        {error}
                        {unverifiedEmail && (
                            <>
                                {" "}
                                <button type="button" className="btn-text" onClick={handleResend} disabled={loading}>
                                    Renvoyer l’e-mail de confirmation
                                </button>
                            </>
                        )}
                    </div>
                )}
                <p className="auth-footer">Pas encore de compte ? <Link to="/register">Créer un compte</Link></p>
            </form>
        </AuthLayout>
    );
}
