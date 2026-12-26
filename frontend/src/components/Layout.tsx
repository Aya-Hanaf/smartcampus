import { Link, NavLink, Outlet, useNavigate } from "react-router-dom";
import { getUser, logout } from "../api/auth";
import NotificationBell from "./NotificationBell";
import "./Layout.css";

export default function Layout() {
    const navigate = useNavigate();
    const isAdmin = getUser()?.role === "ADMIN";

    const handleLogout = async () => {
        await logout();                          // SC-10 : jeton révoqué côté serveur
        navigate("/login", { replace: true });
    };

    return (
        <div className="app">
            <header className="navbar">
                <Link to="/" className="brand">SmartCampus</Link>
                <nav className="nav-links" aria-label="Navigation principale">
                    <NavLink to="/" end>Accueil</NavLink>
                    <NavLink to="/rooms">Salles</NavLink>
                    <NavLink to="/bookings">Mes réservations</NavLink>
                    {isAdmin && <NavLink to="/admin">Administration</NavLink>}
                </nav>
                <div className="nav-actions">
                    <NotificationBell />          {/* SC-64 */}
                    <NavLink to="/profile" className="nav-profile">Mon profil</NavLink>
                    <button type="button" className="btn btn-line" onClick={handleLogout}>Se déconnecter</button>
                </div>
            </header>
            <Outlet />
        </div>
    );
}
