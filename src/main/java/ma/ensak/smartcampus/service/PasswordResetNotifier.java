package ma.ensak.smartcampus.service;

/** Envoie les liens d'authentification par e-mail (ou dans les logs si l'envoi est désactivé). */
public interface PasswordResetNotifier {

    /** SC-31 : lien de réinitialisation du mot de passe. */
    void sendResetLink(String email, String fullName, String link);

    /** SC-30 : lien de confirmation de l'adresse e-mail après l'inscription. */
    void sendAccountConfirmationLink(String email, String fullName, String link);
}