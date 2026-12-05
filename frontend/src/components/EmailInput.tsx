interface EmailInputProps {
    value: string;
    onChange: (value: string) => void;
    disabled?: boolean;
}

/** Champ e-mail avec l'icône d'enveloppe. */
export default function EmailInput({ value, onChange, disabled }: EmailInputProps) {
    return (
        <>
            <label htmlFor="email" className="sr-only">E-mail</label>
            <div className="input-group">
                <input
                    id="email"
                    type="email"
                    placeholder="E-mail de l’école"
                    autoComplete="username"
                    value={value}
                    onChange={(e) => onChange(e.target.value)}
                    disabled={disabled}
                />
                <svg className="input-icon" viewBox="0 0 24 24" aria-hidden="true">
                    <rect x="3" y="5" width="18" height="14" rx="2" />
                    <path d="m3 7 9 6 9-6" />
                </svg>
            </div>
        </>
    );
}