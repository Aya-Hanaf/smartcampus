package ma.ensak.smartcampus.model;

/** Types d'événements de sécurité enregistrés dans AuditEvent. */
public final class AuditEventType {

    public static final String LOGIN_FAILED_3_TIMES = "LOGIN_FAILED_3_TIMES";
    public static final String ACCOUNT_UNLOCKED = "ACCOUNT_UNLOCKED";

    /** SC-32 : un administrateur a changé le rôle d'un utilisateur. */
    public static final String ROLE_CHANGED = "ROLE_CHANGED";

    /** SC-30 : un étudiant a créé son compte. */
    public static final String ACCOUNT_CREATED = "ACCOUNT_CREATED";

    /** SC-31 : mot de passe réinitialisé avec un lien reçu par e-mail. */
    public static final String PASSWORD_RESET = "PASSWORD_RESET";

    /** SC-30 : adresse e-mail confirmée par le lien reçu à l'inscription. */
    public static final String EMAIL_VERIFIED = "EMAIL_VERIFIED";

    /** SC-53 : mot de passe changé par l'utilisateur connecté. */
    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";

    private AuditEventType() {
    }
}
