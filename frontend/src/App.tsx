import { Navigate, Route, Routes, useLocation } from "react-router-dom";
import Layout from "./components/Layout";
import ProtectedAdminRoute from "./components/ProtectedAdminRoute";
import ProtectedRoutes from "./components/ProtectedRoutes";
import AdminClosures from "./pages/admin/AdminClosures";
import AdminDashboard from "./pages/admin/AdminDashboard";
import AdminIssues from "./pages/admin/AdminIssues";
import AdminLayout from "./pages/admin/AdminLayout";
import AdminRequests from "./pages/admin/AdminRequests";
import AdminRoomForm from "./pages/admin/AdminRoomForm";
import AdminRooms from "./pages/admin/AdminRooms";
import AdminSecurity from "./pages/admin/AdminSecurity";
import AdminUsers from "./pages/admin/AdminUsers";
import EditBooking from "./pages/EditBooking";
import ForgotPassword from "./pages/ForgotPassword";
import Home from "./pages/Home";
import Login from "./pages/Login";
import MyBookings from "./pages/MyBookings";
import Profile from "./pages/Profile";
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
                    <Route path="/bookings" element={<MyBookings />} />
                    <Route path="/bookings/:bookingId/edit" element={<EditBooking />} />
                    <Route path="/my-bookings" element={<EmailLink />} />
                    <Route path="/profile" element={<Profile />} />
                    <Route element={<ProtectedAdminRoute />}>
                        <Route path="/admin" element={<AdminLayout />}>
                            <Route index element={<AdminDashboard />} />
                            <Route path="rooms" element={<AdminRooms />} />
                            <Route path="rooms/new" element={<AdminRoomForm />} />
                            <Route path="rooms/:roomId" element={<AdminRoomForm />} />
                            <Route path="users" element={<AdminUsers />} />
                            <Route path="requests" element={<AdminRequests />} />
                            <Route path="security" element={<AdminSecurity />} />
                            <Route path="issues" element={<AdminIssues />} />
                            <Route path="closures" element={<AdminClosures />} />
                        </Route>
                    </Route>
                </Route>
            </Route>

            <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
    );
}

/** Les e-mails de l'API pointent vers /my-bookings?cancel=… (SC-45). */
function EmailLink() {
    const { search } = useLocation();
    return <Navigate to={`/bookings${search}`} replace />;
}
