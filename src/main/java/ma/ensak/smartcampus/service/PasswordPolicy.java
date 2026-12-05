package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;

/** Règles de mot de passe, communes à l'inscription (SC-30) et à la réinitialisation (SC-31). */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72;   // limite de BCrypt

    private PasswordPolicy() {
    }

    public static void check(String password) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new InvalidRequestException(
                    "Le mot de passe doit contenir entre " + MIN_LENGTH + " et " + MAX_LENGTH + " caractères.");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw new InvalidRequestException("Le mot de passe doit contenir au moins une lettre et un chiffre.");
        }
    }
}