import axios from "axios";

const api = axios.create({ baseURL: "/api" });

// Routes publiques : elles affichent leurs propres messages d'erreur, sans redirection vers /login
const PUBLIC_AUTH_ROUTES = ["/auth/login", "/auth/register", "/auth/forgot-password", "/auth/reset-password",
    "/auth/verify-email", "/auth/resend-confirmation"];

api.interceptors.request.use((config) => {
    const token = localStorage.getItem("token");
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
});

api.interceptors.response.use(
    (response) => response,
    (error) => {
        // 401 sur une route protégée = jeton absent, expiré ou révoqué : retour à la page de connexion
        if (error.response?.status === 401
                && !PUBLIC_AUTH_ROUTES.some((route) => error.config?.url?.includes(route))) {
            localStorage.removeItem("token");
            localStorage.removeItem("user");
            window.location.href = "/login";
        }
        return Promise.reject(error);
    }
);

export default api;