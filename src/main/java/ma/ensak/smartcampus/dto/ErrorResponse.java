package ma.ensak.smartcampus.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Format commun des erreurs renvoyées par l'API.
 * "code" est facultatif : il permet au frontend de reconnaître une erreur précise (ex. EMAIL_NOT_VERIFIED).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(int status, String message, String code) {

    public ErrorResponse(int status, String message) {
        this(status, message, null);
    }
}