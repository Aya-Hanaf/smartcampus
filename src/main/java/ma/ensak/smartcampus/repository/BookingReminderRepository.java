package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/** SC-46 : recherche des réservations qui doivent recevoir leur rappel. */
public interface BookingReminderRepository extends JpaRepository<Booking, Long> {

    /**
     * Réservations au statut donné, qui commencent entre "from" (exclu) et "to" (inclus),
     * dont le rappel n'est pas encore parti, et dont l'utilisateur accepte les rappels
     * (null = activés, comme pour les comptes créés avant SC-46).
     */
    @Query("""
            select b from Booking b
            join fetch b.user u
            join fetch b.room r
            join fetch r.building
            where b.status = :status
              and b.reminderSentAt is null
              and b.startTime > :from
              and b.startTime <= :to
              and (u.bookingRemindersEnabled is null or u.bookingRemindersEnabled = true)
            """)
    List<Booking> findDueForReminder(@Param("status") BookingStatus status,
                                     @Param("from") LocalDateTime from,
                                     @Param("to") LocalDateTime to);
}