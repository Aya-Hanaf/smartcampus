package ma.ensak.smartcampus.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * SC-30 : lien de confirmation de l'adresse e-mail.
 * Seule l'empreinte SHA-256 du jeton est stockée : le jeton lui-même n'existe que dans le lien envoyé.
 */
@Entity
@Table(name = "email_verification_tokens")
public class EmailVerificationToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    /** Date d'utilisation : un lien ne sert qu'une fois. */
    @Column(name = "used_at")
    private Instant usedAt;

    protected EmailVerificationToken() {
        // requis par JPA
    }

    public EmailVerificationToken(User user, String tokenHash, Instant expiresAt) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    /** Vrai si le lien n'a pas encore servi et n'a pas expiré. */
    public boolean isUsableAt(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }

    public void markUsed(Instant now) {
        this.usedAt = now;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getTokenHash() { return tokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }
}