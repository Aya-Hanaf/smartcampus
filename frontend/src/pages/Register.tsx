import { useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { isAuthenticated, passwordProblem, register, MIN_PASSWORD_LENGTH } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import EmailInput from "../components/EmailInput";
import PasswordInput from "../components/PasswordInput";
import "./Login.css";

/** SC-30 : créer un compte étudiant avec l'e-mail de l'école. */
export default function Register() {
    const navigate = useNavigate();
    const [fullName, setFullName] = useState("");
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [confirmation, setConfirmation] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [loading, setLoading] = useState(false);

    if (isAuthenticated()) {
        return <Navigate to="/" replace />;
    }

    async function handleSubmit(e: FormEvent<HTMLFormElement>) {
        e.preventDefault();
        setError(null);

        if (!fullName.trim() || !email.trim() || !password || !confirmation) {
            setError("Veuillez remplir tous les champs.");
            return;
        }
        const problem = passwordProblem(password, confirmation);
        if (problem) {
            setError(problem);
            return;
        }

        setLoading(true);
        try {
            await register({ fullName: fullName.trim(), email: email.trim().toLowerCase(), password });
            navigate("/login", {
                replace: true,
                state: { message: "Compte créé. Ouvrez l’e-mail de confirmation que nous venons de vous envoyer, puis connectez-vous." },
            });
        } catch (err) {
            setError(apiErrorMessage(err, {
                400: "Vérifiez vos informations : utilisez bien votre e-mail de l’école.",
                409: "Un compte existe déjà avec cet e-mail.",
            }));
        } finally {
            setLoading(false);
        }
    }

    return (
        <div className="login-page">
            <form className="login-card" onSubmit={handleSubmit} noValidate>
                <h1>Créer un compte</h1>
                <p className="login-subtitle">Réservé aux étudiants, avec l’e-mail de l’école</p>

                {error && <div className="login-error" role="alert">{error}</div>}

                <label htmlFor="fullName" className="sr-only">Nom complet</label>
                <div className="input-group">
                    <input
                        id="fullName"
                        type="text"
                        placeholder="Nom complet"
                        autoComplete="name"
                        value={fullName}
                        onChange={(e) => setFullName(e.target.value)}
                        disabled={loading}
                    />
                    <svg className="input-icon" viewBox="0 0 24 24" aria-hidden="true">
                        <circle cx="12" cy="8" r="4" />
                        <path d="M4 21c0-4 4-6 8-6s8 2 8 6" />
                    </svg>
                </div>

                <EmailInput value={email} onChange={setEmail} disabled={loading} />
                <PasswordInput id="password" label="Mot de passe" value={password} onChange={setPassword}
                               autoComplete="new-password" disabled={loading} />
                <PasswordInput id="confirmation" label="Confirmer le mot de passe" value={confirmation}
                               onChange={setConfirmation} autoComplete="new-password" disabled={loading} />
                <p className="login-hint">Au moins {MIN_PASSWORD_LENGTH} caractères, avec une lettre et un chiffre.</p>

                <button type="submit" className="login-button" disabled={loading}>
                    {loading ? "Création…" : "Créer mon compte"}
                </button>

                <p className="login-footer">
                    Déjà un compte ? <Link to="/login" className="login-link">Se connecter</Link>
                </p>
            </form>
        </div>
    );
}