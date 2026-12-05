import { useState, type FormEvent } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { isAuthenticated, login, resendConfirmation } from "../api/auth";
import { apiErrorCode, apiErrorMessage } from "../api/errors";
import EmailInput from "../components/EmailInput";
import PasswordInput from "../components/PasswordInput";
import "./Login.css";

export default function Login() {
    const navigate = useNavigate();
    const location = useLocation();
    // message transmis par les pages Créer un compte / Nouveau mot de passe
    const stateMessage = (location.state as { message?: string } | null)?.message;

    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [info, setInfo] = useState<string | null>(stateMessage ?? null);
    const [loading, setLoading] = useState(false);
    // SC-30 : e-mail du compte pas encore confirmé, pour proposer de renvoyer le lien
    const [unverifiedEmail, setUnverifiedEmail] = useState<string | null>(null);

    // Déjà connecté : pas besoin de revoir la page de connexion
    if (isAuthenticated()) {
        return <Navigate to="/" replace />;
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
            navigate("/", { replace: true });   // critère 1 de SC-9 : accès à l'application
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
        <div className="login-page">
            <form className="login-card" onSubmit={handleSubmit} noValidate>
                <h1>SmartCampus</h1>
                <p className="login-subtitle">Connectez-vous avec votre e-mail de l’école</p>

                {info && !error && <div className="login-success" role="status">{info}</div>}
                {error && (
                    <div className="login-error" role="alert">
                        {error}
                        {unverifiedEmail && (
                            <>
                                {" "}
                                <button type="button" className="login-link" onClick={handleResend} disabled={loading}>
                                    Renvoyer l’e-mail de confirmation
                                </button>
                            </>
                        )}
                    </div>
                )}

                <EmailInput value={email} onChange={setEmail} disabled={loading} />
                <PasswordInput id="password" label="Mot de passe" value={password} onChange={setPassword}
                               autoComplete="current-password" disabled={loading} />

                <div className="login-options">
                    <Link to="/forgot-password" className="login-link">Mot de passe oublié ?</Link>
                </div>

                <button type="submit" className="login-button" disabled={loading}>
                    {loading ? "Connexion…" : "Se connecter"}
                </button>

                <p className="login-footer">
                    Pas encore de compte ? <Link to="/register" className="login-link">Créer un compte</Link>
                </p>
            </form>
        </div>
    );
}