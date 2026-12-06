import { useState } from "react";

interface PasswordInputProps {
    id: string;
    label: string;
    value: string;
    onChange: (value: string) => void;
    autoComplete: "current-password" | "new-password";
    disabled?: boolean;
}

/** Champ mot de passe avec le bouton « œil » pour afficher ou masquer la saisie. */
export default function PasswordInput({ id, label, value, onChange, autoComplete, disabled }: PasswordInputProps) {
    const [visible, setVisible] = useState(false);

    return (
        <>
            <label htmlFor={id} className="sr-only">{label}</label>
            <div className="input-group">
                <input
                    id={id}
                    type={visible ? "text" : "password"}
                    placeholder={label}
                    autoComplete={autoComplete}
                    value={value}
                    onChange={(e) => onChange(e.target.value)}
                    disabled={disabled}
                />
                <button
                    type="button"
                    className="input-icon-button"
                    onClick={() => setVisible((v) => !v)}
                    aria-label={visible ? "Masquer le mot de passe" : "Afficher le mot de passe"}
                >
                    <svg className="input-icon" viewBox="0 0 24 24" aria-hidden="true">
                        <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z" />
                        <circle cx="12" cy="12" r="3" />
                        {visible && <path d="M3 3l18 18" />}
                    </svg>
                </button>
            </div>
        </>
    );
}