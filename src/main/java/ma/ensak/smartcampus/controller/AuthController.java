package ma.ensak.smartcampus.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import ma.ensak.smartcampus.dto.ChangePasswordRequest;
import ma.ensak.smartcampus.dto.CurrentUserResponse;
import ma.ensak.smartcampus.dto.ForgotPasswordRequest;
import ma.ensak.smartcampus.dto.LoginRequest;
import ma.ensak.smartcampus.dto.LoginResponse;
import ma.ensak.smartcampus.dto.RegisterRequest;
import ma.ensak.smartcampus.dto.ResetPasswordRequest;
import ma.ensak.smartcampus.dto.VerifyEmailRequest;
import ma.ensak.smartcampus.service.AuthService;
import ma.ensak.smartcampus.service.EmailVerificationService;
import ma.ensak.smartcampus.service.LoginRateLimiter;
import ma.ensak.smartcampus.service.PasswordChangeService;
import ma.ensak.smartcampus.service.PasswordResetService;
import ma.ensak.smartcampus.service.RegistrationService;
import ma.ensak.smartcampus.service.TokenRevocationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final TokenRevocationService tokenRevocationService;
    private final RegistrationService registrationService;
    private final PasswordResetService passwordResetService;
    private final EmailVerificationService emailVerificationService;
    private final LoginRateLimiter loginRateLimiter;
    private final PasswordChangeService passwordChangeService;

    public AuthController(AuthService authService,
                          TokenRevocationService tokenRevocationService,
                          RegistrationService registrationService,
                          PasswordResetService passwordResetService,
                          EmailVerificationService emailVerificationService,
                          LoginRateLimiter loginRateLimiter,
                          PasswordChangeService passwordChangeService) {
        this.authService = authService;
        this.tokenRevocationService = tokenRevocationService;
        this.registrationService = registrationService;
        this.passwordResetService = passwordResetService;
        this.emailVerificationService = emailVerificationService;
        this.loginRateLimiter = loginRateLimiter;
        this.passwordChangeService = passwordChangeService;
    }

    /**
     * SC-9 : connexion avec e-mail et mot de passe, renvoie un JWT.
     * SC-66 : au-delà de 10 tentatives par minute depuis la même IP -> 429.
     */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        loginRateLimiter.checkAndRecord(httpRequest.getRemoteAddr());
        return authService.login(request);
    }

    /** SC-30 : création d'un compte étudiant (route publique). */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public CurrentUserResponse register(@Valid @RequestBody RegisterRequest request) {
        return registrationService.register(request);
    }

    /** SC-30 : confirmation de l'adresse e-mail avec le lien reçu (utilisé par la page React). */
    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        emailVerificationService.confirm(request.token());
    }

    /**
     * SC-55 : même confirmation, directement depuis le lien (GET /api/auth/verify?token=...).
     * Lien à usage unique, valable 24 h ; expiré ou déjà utilisé -> 400.
     */
    @GetMapping("/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyEmailFromLink(@RequestParam String token) {
        emailVerificationService.confirm(token);
    }

    /** SC-30 : renvoie un lien de confirmation. Toujours 204, que le compte existe ou non. */
    @PostMapping("/resend-confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendConfirmation(@Valid @RequestBody ForgotPasswordRequest request) {
        emailVerificationService.resend(request.email());
    }

    /** SC-31 : demande d'un lien de réinitialisation. Toujours 204, que le compte existe ou non. */
    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.email());
    }

    /** SC-31 : nouveau mot de passe à partir du lien reçu. */
    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.token(), request.password());
    }

    /**
     * SC-53 : changement du mot de passe par l'utilisateur connecté (jeton obligatoire).
     * Tous les jetons existants sont ensuite révoqués : il faut se reconnecter.
     */
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal UserDetails principal,
                               @Valid @RequestBody ChangePasswordRequest request) {
        passwordChangeService.changePassword(principal.getUsername(),
                request.currentPassword(), request.newPassword());
    }

    /** SC-33 : utilisateur connecté (route protégée : jeton JWT obligatoire). */
    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal UserDetails principal) {
        return authService.currentUser(principal.getUsername());
    }

    /**
     * SC-10 : déconnexion sécurisée. Le jeton est révoqué côté serveur :
     * il est refusé (401) même s'il n'a pas encore expiré.
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        // le filtre a déjà vérifié que l'en-tête commence par "Bearer " et que le jeton est valide
        tokenRevocationService.revoke(authorization.substring(BEARER_PREFIX.length()).trim());
    }
}