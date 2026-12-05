package ma.ensak.smartcampus.service;

/** SC-31 : envoie le lien de réinitialisation à l'utilisateur. */
public interface PasswordResetNotifier {

    void sendResetLink(String email, String fullName, String link);
}