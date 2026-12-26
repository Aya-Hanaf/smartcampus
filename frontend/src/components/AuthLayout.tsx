import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import "./AuthLayout.css";

interface AuthLayoutProps {
    title: string;
    lead: string;
    /** Bouton en haut à droite. */
    action?: { to: string; label: string };
    children: ReactNode;
}

/** Présentation commune aux pages de compte : grand titre à gauche, formulaire à droite. */
export default function AuthLayout({ title, lead, action = { to: "/login", label: "Se connecter" }, children }: AuthLayoutProps) {
    return (
        <div className="auth-page">
            <header className="auth-header">
                <span className="brand">SmartCampus</span>
                <Link to={action.to} className="btn">{action.label}</Link>
            </header>
            <main className="auth-main">
                <div className="auth-intro">
                    <h1 className="title">{title}</h1>
                    <p className="lead">{lead}</p>
                </div>
                {children}
            </main>
        </div>
    );
}
