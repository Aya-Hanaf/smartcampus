package ma.ensak.smartcampus.repository;

import jakarta.persistence.LockModeType;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    /** Statuts qui bloquent une salle : une demande en attente bloque aussi le créneau. */
    List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    /**
     * SC-37 : deux créneaux [début, fin[ se chevauchent si chacun commence avant la fin de l'autre.
     * 10h-12h et 12h-14h ne se chevauchent pas (fin = début de l'autre).
     */
    @Query("""
            select count(b) > 0 from Booking b
            where b.room.id = :roomId
              and b.status in :statuses
              and b.startTime < :end
              and b.endTime > :start
            """)
    boolean existsOverlap(@Param("roomId") Long roomId,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end,
                          @Param("statuses") Collection<BookingStatus> statuses);

    /** SC-14 (Aymen) : identifiants des salles déjà prises sur un créneau, à exclure de la recherche. */
    @Query("""
            select distinct b.room.id from Booking b
            where b.status in :statuses
              and b.startTime < :end
              and b.endTime > :start
            """)
    List<Long> findBookedRoomIds(@Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end,
                                 @Param("statuses") Collection<BookingStatus> statuses);

    /** SC-38 : mes réservations, avec la salle et le bâtiment chargés en une requête. */
    @Query("""
            select b from Booking b
            join fetch b.room r
            join fetch r.building
            where b.user.id = :userId
            order by b.startTime asc
            """)
    List<Booking> findAllOfUser(@Param("userId") Long userId);

    /** Quota étudiant (règle 5) : nombre de réservations actives à venir. */
    @Query("""
            select count(b) from Booking b
            where b.user.id = :userId
              and b.status in :statuses
              and b.startTime > :now
            """)
    long countUpcoming(@Param("userId") Long userId,
                       @Param("now") LocalDateTime now,
                       @Param("statuses") Collection<BookingStatus> statuses);

    /**
     * Verrouille la ligne de la salle jusqu'à la fin de la transaction (SELECT ... FOR UPDATE).
     * Deux réservations simultanées de la même salle passent donc l'une après l'autre :
     * la seconde voit la première et reçoit 409 (règle de gestion 1).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findRoomForUpdate(@Param("id") Long id);
}
