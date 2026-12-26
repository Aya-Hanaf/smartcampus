package ma.ensak.smartcampus.model;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import java.time.LocalDateTime;

@Entity
@DynamicUpdate
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private int failedLogins = 0;

    private LocalDateTime lockedUntil;

    /**
     * SC-31 : version des jetons. Augmentée à chaque réinitialisation du mot de passe :
     * les jetons portant une ancienne version sont refusés (sessions ouvertes invalidées).
     * Nullable pour s'ajouter sans problème aux tables existantes (null = 0).
     */
    @Column(name = "token_version")
    private Integer tokenVersion;

    /**
     * SC-30 : adresse e-mail confirmée par le lien reçu à l'inscription.
     * null = compte créé avant SC-30 ou par l'administrateur : considéré comme confirmé.
     */
    @Column(name = "email_verified")
    private Boolean emailVerified;

    /**
     * SC-46 : rappels une heure avant les réservations.
     * Nullable pour s'ajouter sans problème aux tables existantes (null = activés).
     */
    @Column(name = "booking_reminders_enabled")
    private Boolean bookingRemindersEnabled;

    protected User() {
        // requis par JPA
    }

    public User(String email, String passwordHash, String fullName, Role role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.role = role;
    }

    /** Vrai si le compte est encore verrouillé à l'instant donné. */
    public boolean isLockedAt(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    public Long getId() { return id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public int getFailedLogins() { return failedLogins; }
    public void setFailedLogins(int failedLogins) { this.failedLogins = failedLogins; }

    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(LocalDateTime lockedUntil) { this.lockedUntil = lockedUntil; }

    public int getTokenVersion() {
        return tokenVersion == null ? 0 : tokenVersion;
    }

    /** SC-31 : invalide tous les jetons déjà émis pour cet utilisateur. */
    public void invalidateTokens() {
        this.tokenVersion = getTokenVersion() + 1;
    }

    public boolean isEmailVerified() {
        return emailVerified == null || emailVerified;
    }

    public void setEmailVerified(boolean emailVerified) {
        this.emailVerified = emailVerified;
    }

    /** SC-46 */
    public boolean isBookingRemindersEnabled() {
        return bookingRemindersEnabled == null || bookingRemindersEnabled;
    }

    public void setBookingRemindersEnabled(boolean bookingRemindersEnabled) {
        this.bookingRemindersEnabled = bookingRemindersEnabled;
    }
}
