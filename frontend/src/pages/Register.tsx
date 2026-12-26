import { useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { isAuthenticated, passwordProblem, register, MIN_PASSWORD_LENGTH, MAX_PASSWORD_LENGTH } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import EmailInput from "../components/EmailInput";
import PasswordInput from "../components/PasswordInput";
import AuthLayout from "../components/AuthLayout";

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
        return <Navigate to="/rooms" replace />;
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
        <AuthLayout title="Rejoignez votre campus"
                    lead="Créez votre compte étudiant avec l’e-mail de l’école. Un lien de confirmation vous sera envoyé.">
            <form className="auth-card" onSubmit={handleSubmit} noValidate>
                <h2 className="heading">Créer un compte</h2>
                <label className="field">
                    Nom complet
                    <input className="input" type="text" autoComplete="name" maxLength={100} value={fullName}
                           onChange={(e) => setFullName(e.target.value)} disabled={loading} />
                </label>
                <EmailInput value={email} onChange={setEmail} disabled={loading} />
                <PasswordInput id="password" label="Mot de passe" value={password} onChange={setPassword}
                               autoComplete="new-password" disabled={loading} />
                <p className="small muted">{MIN_PASSWORD_LENGTH} à {MAX_PASSWORD_LENGTH} caractères, avec une lettre et un chiffre.</p>
                <PasswordInput id="confirmation" label="Confirmer le mot de passe" value={confirmation}
                               onChange={setConfirmation} autoComplete="new-password" disabled={loading} />
                {confirmation && password !== confirmation && (
                    <p className="small muted" role="status">Les mots de passe ne correspondent pas encore.</p>
                )}
                <button type="submit" className="btn btn-wide" disabled={loading}>
                    {loading ? "Création…" : "Créer mon compte"}
                </button>
                {error && <p className="alert alert-error" role="alert">{error}</p>}
                <p className="auth-footer">Déjà un compte ? <Link to="/login">Se connecter</Link></p>
            </form>
        </AuthLayout>
    );
}
