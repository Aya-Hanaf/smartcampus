import { useState, type FormEvent } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { passwordProblem, resetPassword, MAX_PASSWORD_LENGTH, MIN_PASSWORD_LENGTH } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import PasswordInput from "../components/PasswordInput";
import AuthLayout from "../components/AuthLayout";

/** SC-31 : choisir un nouveau mot de passe depuis le lien reçu par e-mail (/reset-password?token=...). */
export default function ResetPassword() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const token = searchParams.get("token");

    const [password, setPassword] = useState("");
    const [confirmation, setConfirmation] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [loading, setLoading] = useState(false);

    async function handleSubmit(e: FormEvent<HTMLFormElement>) {
        e.preventDefault();
        setError(null);
        if (!token) return;

        const problem = passwordProblem(password, confirmation);
        if (problem) {
            setError(problem);
            return;
        }

        setLoading(true);
        try {
            await resetPassword(token, password);
            navigate("/login", {
                replace: true,
                state: { message: "Mot de passe modifié. Vous pouvez vous connecter." },
            });
        } catch (err) {
            setError(apiErrorMessage(err, {
                400: "Ce lien est invalide ou a expiré. Demandez un nouveau lien.",
            }));
        } finally {
            setLoading(false);
        }
    }

    return (
        <AuthLayout title="Repartez sur de bonnes bases" lead="Choisissez un nouveau mot de passe, puis connectez-vous avec.">
            <form className="auth-card" onSubmit={handleSubmit} noValidate>
                <h2 className="heading">Nouveau mot de passe</h2>
                {!token ? (
                    <p className="alert alert-error" role="alert">
                        Lien incomplet. Utilisez le lien reçu par e-mail, ou demandez-en un nouveau.
                    </p>
                ) : (
                    <>
                        <PasswordInput id="password" label="Nouveau mot de passe" value={password}
                                       onChange={setPassword} autoComplete="new-password" disabled={loading} />
                        <PasswordInput id="confirmation" label="Confirmer le mot de passe" value={confirmation}
                                       onChange={setConfirmation} autoComplete="new-password" disabled={loading} />
                        <p className="small muted">{MIN_PASSWORD_LENGTH} à {MAX_PASSWORD_LENGTH} caractères, avec une lettre et un chiffre.</p>
                        <button type="submit" className="btn btn-wide" disabled={loading}>
                            {loading ? "Enregistrement…" : "Enregistrer"}
                        </button>
                        {error && <p className="alert alert-error" role="alert">{error}</p>}
                    </>
                )}
                <p className="auth-footer"><Link to="/forgot-password">Demander un nouveau lien</Link></p>
            </form>
        </AuthLayout>
    );
}
