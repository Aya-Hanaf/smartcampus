interface FavoriteButtonProps {
    name: string;
    active: boolean;
    onToggle: () => void;
    withText?: boolean;
}

/** SC-61 : étoile « favori ». */
export default function FavoriteButton({ name, active, onToggle, withText = false }: FavoriteButtonProps) {
    return (
        <button type="button" className={`favorite${withText ? " btn btn-line" : ""}`} aria-pressed={active}
                aria-label={active ? `Retirer ${name} des favoris` : `Ajouter ${name} aux favoris`} onClick={onToggle}>
            <svg aria-hidden="true" width="24" height="24" viewBox="0 0 24 24" fill={active ? "#1f66ea" : "none"}
                 stroke={active ? "#1f66ea" : "currentColor"} strokeWidth="1.7" strokeLinejoin="round">
                <path d="M12 3.2l2.7 5.6 6.1.8-4.5 4.2 1.1 6.1L12 17l-5.4 2.9 1.1-6.1L3.2 9.6l6.1-.8z" />
            </svg>
            {withText && (active ? "Dans mes favoris" : "Ajouter aux favoris")}
        </button>
    );
}
