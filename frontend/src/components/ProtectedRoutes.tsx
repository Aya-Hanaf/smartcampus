import { Navigate, Outlet, useLocation } from "react-router-dom";
import { isAuthenticated } from "../api/auth";

/** Laisse passer vers les pages protégées seulement si l'utilisateur est connecté. */
export default function ProtectedRoutes() {
    const location = useLocation();
    if (isAuthenticated()) return <Outlet />;

    // après connexion, on revient à la page demandée (ex. lien reçu par e-mail)
    const from = location.pathname === "/" ? undefined : location.pathname + location.search;
    return <Navigate to="/login" replace state={{ from }} />;
}
