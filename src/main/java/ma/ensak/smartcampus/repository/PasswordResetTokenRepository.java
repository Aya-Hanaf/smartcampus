package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.PasswordResetToken;
import ma.ensak.smartcampus.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    /** Une nouvelle demande annule les liens précédents de l'utilisateur. */
    @Modifying
    @Query("delete from PasswordResetToken t where t.user = :user")
    int deleteAllForUser(@Param("user") User user);

    /** Ménage : supprime les liens expirés. */
    @Modifying
    @Query("delete from PasswordResetToken t where t.expiresAt < :now")
    int deleteExpired(@Param("now") Instant now);
}