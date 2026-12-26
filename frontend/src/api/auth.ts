import api from "./axios";

// Même clé que dans axios.ts et Layout.tsx
const TOKEN_KEY = "token";
const USER_KEY = "user";

export type Role = "STUDENT" | "TEACHER" | "ADMIN";

export interface SessionUser {
    email: string;
    fullName: string;
    role: Role;
}

/** Réponse de POST /api/auth/login (LoginResponse côté backend). */
export interface LoginResponse extends SessionUser {
    token: string;
    tokenType: string;
    expiresIn: number;
}

/** Corps de POST /api/auth/register (SC-30). */
export interface RegisterRequest {
    fullName: string;
    email: string;
    password: string;
}

export const MIN_PASSWORD_LENGTH = 8;
export const MAX_PASSWORD_LENGTH = 72;

/** Règles du mot de passe, vérifiées aussi côté backend. Renvoie null si tout est correct. */
export function passwordProblem(password: string, confirmation: string): string | null {
    if (password.length < MIN_PASSWORD_LENGTH || password.length > MAX_PASSWORD_LENGTH) {
        return `Le mot de passe doit contenir entre ${MIN_PASSWORD_LENGTH} et ${MAX_PASSWORD_LENGTH} caractères.`;
    }
    if (!/[A-Za-z]/.test(password) || !/\d/.test(password)) {
        return "Le mot de passe doit contenir au moins une lettre et un chiffre.";
    }
    if (password !== confirmation) {
        return "Les deux mots de passe ne correspondent pas.";
    }
    return null;
}

export async function login(email: string, password: string): Promise<LoginResponse> {
    const { data } = await api.post<LoginResponse>("/auth/login", { email, password });
    localStorage.setItem(TOKEN_KEY, data.token);
    localStorage.setItem(USER_KEY, JSON.stringify({
        email: data.email,
        fullName: data.fullName,
        role: data.role,
    }));
    return data;
}

/** SC-30 : création d'un compte étudiant avec l'e-mail de l'école. */
export async function register(request: RegisterRequest): Promise<void> {
    await api.post("/auth/register", request);
}

/** SC-31 : demande d'un lien de réinitialisation, envoyé par e-mail. */
export async function forgotPassword(email: string): Promise<void> {
    await api.post("/auth/forgot-password", { email });
}

/** SC-31 : choix d'un nouveau mot de passe à partir du lien reçu. */
export async function resetPassword(token: string, password: string): Promise<void> {
    await api.post("/auth/reset-password", { token, password });
}

/** SC-30 : confirme l'adresse e-mail avec le jeton du lien reçu à l'inscription. */
export async function verifyEmail(token: string): Promise<void> {
    await api.post("/auth/verify-email", { token });
}

/** SC-30 : renvoie un lien de confirmation (réponse identique que le compte existe ou non). */
export async function resendConfirmation(email: string): Promise<void> {
    await api.post("/auth/resend-confirmation", { email });
}

/** Met à jour le nom affiché après une modification du profil (SC-54). */
export function updateStoredName(fullName: string): void {
    const user = getUser();
    if (user) localStorage.setItem(USER_KEY, JSON.stringify({ ...user, fullName }));
}

export function getUser(): SessionUser | null {
    try {
        const raw = localStorage.getItem(USER_KEY);
        return raw ? (JSON.parse(raw) as SessionUser) : null;
    } catch {
        return null;
    }
}

/** Efface la session du navigateur (le jeton n'est plus valable côté serveur). */
export function clearSession(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
}

/** Vrai si un jeton est présent ET pas encore expiré (le JWT expire après 1 h). */
export function isAuthenticated(): boolean {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) return false;
    try {
        const payload = JSON.parse(atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
        return typeof payload.exp === "number" && payload.exp * 1000 > Date.now();
    } catch {
        return false;
    }
}

/** SC-10 : déconnexion sécurisée. Le jeton est révoqué côté serveur, puis effacé du navigateur. */
export async function logout(): Promise<void> {
    try {
        await api.post("/auth/logout");
    } catch {
        // jeton déjà expiré ou serveur injoignable : on déconnecte quand même localement
    } finally {
        clearSession();
    }
}
