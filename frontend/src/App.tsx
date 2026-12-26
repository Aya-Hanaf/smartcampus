import { Navigate, Route, Routes } from "react-router-dom";
import Layout from "./components/Layout";
import ProtectedRoutes from "./components/ProtectedRoutes";
import ForgotPassword from "./pages/ForgotPassword";
import Home from "./pages/Home";
import Login from "./pages/Login";
import Register from "./pages/Register";
import ResetPassword from "./pages/ResetPassword";
import RoomDetails from "./pages/RoomDetails";
import Rooms from "./pages/Rooms";
import VerifyEmail from "./pages/VerifyEmail";
import Weekly from "./pages/Weekly";

export default function App() {
    return (
        <Routes>
            {/* Pages publiques */}
            <Route path="/login" element={<Login />} />
            <Route path="/register" element={<Register />} />
            <Route path="/signup" element={<Register />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />
            <Route path="/reset-password" element={<ResetPassword />} />
            <Route path="/verify-email" element={<VerifyEmail />} />

            {/* Pages réservées aux utilisateurs connectés */}
            <Route element={<ProtectedRoutes />}>
                <Route element={<Layout />}>
                    <Route path="/" element={<Home />} />
                    <Route path="/rooms" element={<Rooms />} />
                    <Route path="/rooms/weekly" element={<Weekly />} />
                    <Route path="/rooms/:roomId" element={<RoomDetails />} />
                </Route>
            </Route>

            <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
    );
}
