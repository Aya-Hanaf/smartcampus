interface EmailInputProps {
    value: string;
    onChange: (value: string) => void;
    disabled?: boolean;
}

/** Champ e-mail de l'école. */
export default function EmailInput({ value, onChange, disabled }: EmailInputProps) {
    return (
        <label className="field">
            E-mail de l’école
            <input
                className="input"
                type="email"
                placeholder="prenom.nom@ensak.ma"
                autoComplete="username"
                maxLength={254}
                value={value}
                onChange={(e) => onChange(e.target.value)}
                disabled={disabled}
            />
        </label>
    );
}
