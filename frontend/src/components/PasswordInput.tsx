import { useState } from "react";

interface PasswordInputProps {
    id: string;
    label: string;
    value: string;
    onChange: (value: string) => void;
    autoComplete: "current-password" | "new-password";
    disabled?: boolean;
}

/** Champ mot de passe avec un bouton pour afficher ou masquer la saisie. */
export default function PasswordInput({ id, label, value, onChange, autoComplete, disabled }: PasswordInputProps) {
    const [visible, setVisible] = useState(false);

    return (
        <div className="field">
            <label htmlFor={id}>{label}</label>
            <div className="password-box">
                <input
                    id={id}
                    className="input"
                    type={visible ? "text" : "password"}
                    autoComplete={autoComplete}
                    maxLength={72}
                    value={value}
                    onChange={(e) => onChange(e.target.value)}
                    disabled={disabled}
                />
                <button type="button" onClick={() => setVisible((v) => !v)}
                        aria-label={visible ? "Masquer le mot de passe" : "Afficher le mot de passe"}>
                    {visible ? "Masquer" : "Afficher"}
                </button>
            </div>
        </div>
    );
}
