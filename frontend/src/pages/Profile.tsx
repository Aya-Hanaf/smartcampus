import { useEffect, useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { clearSession, MAX_PASSWORD_LENGTH, MIN_PASSWORD_LENGTH, passwordProblem, updateStoredName, type Role, type SessionUser } from "../api/auth";
import { apiErrorMessage } from "../api/errors";
import { changePassword, getProfile, getReminders, setReminders, updateProfile } from "../api/profile";
import PasswordInput from "../components/PasswordInput";
import "./Profile.css";

const ROLE_LABELS: Record<Role, string> = { STUDENT: "Étudiant", TEACHER: "Enseignant", ADMIN: "Administrateur" };

/** SC-54 : mon profil, mon mot de passe (SC-53) et mes rappels (SC-46). */
export default function Profile() {
    const [profile, setProfile] = useState<SessionUser | null>(null);
    const [reminders, setRemindersState] = useState<boolean | null>(null);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        let active = true;
        Promise.all([getProfile(), getReminders()])
            .then(([user, enabled]) => {
                if (!active) return;
                setProfile(user);
                setRemindersState(enabled);
            })
            .catch((err) => { if (active) setError(apiErrorMessage(err)); });
        return () => { active = false; };
    }, []);

    return (
        <main className="wrap">
            <h1 className="title title-center">Mon profil</h1>
            {error && <p className="alert alert-error" role="alert" style={{ marginTop: 32 }}>{error}</p>}
            {!error && !profile && <p className="lead lead-center" role="status">Chargement…</p>}
            {profile && reminders !== null && (
                <div className="cards profile-cards">
                    <IdentityCard profile={profile} />
                    <PasswordCard />
                    <RemindersCard initial={reminders} />
                </div>
            )}
        </main>
    );
}

function IdentityCard({ profile }: { profile: SessionUser }) {
    const [fullName, setFullName] = useState(profile.fullName);
    const [saving, setSaving] = useState(false);
    const [saved, setSaved] = useState(false);
    const [error, setError] = useState<string | null>(null);

    async function save(event: FormEvent) {
        event.preventDefault();
        setSaved(false);
        setError(null);
        if (!fullName.trim()) {
            setError("Veuillez saisir votre nom complet.");
            return;
        }
        setSaving(true);
        try {
            const updated = await updateProfile(fullName.trim());
            setFullName(updated.fullName);
            updateStoredName(updated.fullName);
            setSaved(true);
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setSaving(false);
        }
    }

    return (
        <form className="card stack" aria-label="Identité" onSubmit={save} noValidate>
            <h2 className="heading">Identité</h2>
            <label className="field">Nom complet
                <input className="input" type="text" maxLength={100} autoComplete="name" value={fullName} onChange={(event) => {
                    setFullName(event.target.value);
                    setSaved(false);
                }} />
            </label>
            <div className="profile-fact"><p>E-mail de l’école</p><p className="muted">{profile.email}</p></div>
            <div className="profile-fact"><p>Rôle</p><p className="muted">{ROLE_LABELS[profile.role]}</p></div>
            <button type="submit" className="btn" disabled={saving}>{saving ? "Enregistrement…" : "Enregistrer"}</button>
            {error && <p className="alert alert-error" role="alert">{error}</p>}
            {saved && <p className="alert alert-success" role="status">Votre nom est enregistré.</p>}
        </form>
    );
}

function PasswordCard() {
    const navigate = useNavigate();
    const [current, setCurrent] = useState("");
    const [password, setPassword] = useState("");
    const [confirmation, setConfirmation] = useState("");
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);

    async function save(event: FormEvent) {
        event.preventDefault();
        const problem = current ? passwordProblem(password, confirmation) : "Veuillez saisir votre mot de passe actuel.";
        setError(problem);
        if (problem) return;
        setSaving(true);
        try {
            await changePassword(current, password);
            clearSession();   // le serveur a révoqué tous les jetons, celui-ci compris
            navigate("/login", { replace: true, state: { message: "Mot de passe modifié. Reconnectez-vous avec le nouveau." } });
        } catch (err) {
            setError(apiErrorMessage(err));
            setSaving(false);
        }
    }

    return (
        <form className="card stack" aria-label="Mot de passe" onSubmit={save} noValidate>
            <h2 className="heading">Mot de passe</h2>
            <PasswordInput id="current-password" label="Mot de passe actuel" value={current} onChange={setCurrent}
                           autoComplete="current-password" disabled={saving} />
            <PasswordInput id="new-password" label="Nouveau mot de passe" value={password} onChange={setPassword}
                           autoComplete="new-password" disabled={saving} />
            <PasswordInput id="confirm-password" label="Confirmer le nouveau" value={confirmation} onChange={setConfirmation}
                           autoComplete="new-password" disabled={saving} />
            <p className="small muted">
                {MIN_PASSWORD_LENGTH} à {MAX_PASSWORD_LENGTH} caractères, avec une lettre et un chiffre. Vous devrez ensuite vous reconnecter.
            </p>
            <button type="submit" className="btn" disabled={saving}>{saving ? "Modification…" : "Changer le mot de passe"}</button>
            {error && <p className="alert alert-error" role="alert">{error}</p>}
        </form>
    );
}

function RemindersCard({ initial }: { initial: boolean }) {
    const [enabled, setEnabled] = useState(initial);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);

    async function toggle() {
        setSaving(true);
        setError(null);
        try {
            setEnabled(await setReminders(!enabled));
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setSaving(false);
        }
    }

    return (
        <section className="card stack" aria-label="Rappels">
            <h2 className="heading">Rappels</h2>
            <p className="muted">Recevez un rappel une heure avant chaque réservation.</p>
            <button type="button" className="switch" role="switch" aria-checked={enabled} onClick={toggle} disabled={saving}>
                {enabled ? "Rappels activés" : "Rappels désactivés"}<span aria-hidden="true" />
            </button>
            {error && <p className="alert alert-error" role="alert">{error}</p>}
        </section>
    );
}
