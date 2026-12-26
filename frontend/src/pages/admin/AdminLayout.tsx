import { NavLink, Outlet } from "react-router-dom";
import "./Admin.css";

const SECTIONS = [
    { to: "/admin", label: "Occupation" },
    { to: "/admin/rooms", label: "Salles" },
    { to: "/admin/users", label: "Utilisateurs" },
    { to: "/admin/requests", label: "Demandes d’amphi" },
    { to: "/admin/security", label: "Sécurité" },
    { to: "/admin/issues", label: "Signalements" },
    { to: "/admin/closures", label: "Fermetures" },
];

/** Espace d'administration : visible et accessible seulement avec le rôle administrateur. */
export default function AdminLayout() {
    return (
        <main className="wrap admin">
            <div className="admin-tabs">
                <nav className="tabs" aria-label="Sections d’administration">
                    {SECTIONS.map(({ to, label }) => (
                        <NavLink key={to} to={to} end={to === "/admin"} className="tab">{label}</NavLink>
                    ))}
                </nav>
            </div>
            <Outlet />
        </main>
    );
}
