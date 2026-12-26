import { useState } from "react";
import { changeUserRole, getUsers, type AdminUser } from "../../api/admin";
import { getUser, type Role } from "../../api/auth";
import { apiErrorMessage } from "../../api/errors";
import ApiState from "../../components/ApiState";
import { useApiData } from "../../components/useApiData";

const ROLES: { value: Role; label: string }[] = [
    { value: "STUDENT", label: "Étudiant" },
    { value: "TEACHER", label: "Enseignant" },
    { value: "ADMIN", label: "Admin" },
];

export default function AdminUsers() {
    const { result, reload } = useApiData(getUsers);
    const [search, setSearch] = useState("");
    const query = search.trim().toLowerCase();
    const users = result.status === "ready"
        ? result.data.filter((user) => `${user.fullName} ${user.email}`.toLowerCase().includes(query))
        : [];

    return (
        <>
            <h1 className="title title-center">Qui fait quoi</h1>
            <ApiState result={result} />
            {result.status === "ready" && (
                <>
                    <label className="field user-search">Rechercher un nom ou un e-mail
                        <input className="input" type="search" value={search} onChange={(event) => setSearch(event.target.value)} />
                    </label>
                    {users.length === 0 && <div className="card state"><p className="muted">Aucun utilisateur trouvé.</p></div>}
                    <section className="cards" aria-label="Utilisateurs">
                        {users.map((user) => <UserCard key={user.id} user={user} onChanged={reload} />)}
                    </section>
                </>
            )}
        </>
    );
}

function UserCard({ user, onChanged }: { user: AdminUser; onChanged: () => Promise<void> }) {
    const [busy, setBusy] = useState(false);
    const [error, setError] = useState<string | null>(null);

    async function setRole(role: Role) {
        if (role === user.role) return;
        setBusy(true);
        setError(null);
        try {
            await changeUserRole(user.id, role);
            await onChanged();
        } catch (err) {
            setError(apiErrorMessage(err));
        } finally {
            setBusy(false);
        }
    }

    return (
        <article className="card admin-card">
            <div>
                <h2 className="subheading">{user.fullName}</h2>
                <p className="muted">{user.email}</p>
            </div>
            {user.email === getUser()?.email ? (
                <p className="muted">Votre compte. Vous ne pouvez pas changer votre propre rôle.</p>
            ) : (
                <div className="role-picker" role="group" aria-label={`Rôle de ${user.fullName}`}>
                    {ROLES.map(({ value, label }) => (
                        <button key={value} type="button" aria-pressed={user.role === value} disabled={busy} onClick={() => setRole(value)}>{label}</button>
                    ))}
                </div>
            )}
            {error && <p className="alert alert-error" role="alert">{error}</p>}
        </article>
    );
}
