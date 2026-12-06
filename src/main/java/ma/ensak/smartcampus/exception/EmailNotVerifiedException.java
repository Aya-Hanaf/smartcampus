package ma.ensak.smartcampus.exception;

public class EmailNotVerifiedException extends RuntimeException {

    public static final String CODE = "EMAIL_NOT_VERIFIED";

    public EmailNotVerifiedException() {
        super("Confirmez d'abord votre adresse e-mail avec le lien reçu à l'inscription.");
    }
}