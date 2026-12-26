import { Navigate, Outlet } from "react-router-dom";
import { getUser } from "../api/auth";

export default function ProtectedAdminRoute() {
    const user = getUser();
    return user?.role === "ADMIN" ? <Outlet /> : <Navigate to="/" replace />;
}
