package ma.ensak.smartcampus.repository;

import jakarta.persistence.LockModeType;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Room;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
            select b.room.id as roomId, b.startTime as startTime,
                   b.endTime as endTime, b.status as status
            from Booking b
            where b.startTime < :end and b.endTime > :start
              and b.status <> ma.ensak.smartcampus.model.BookingStatus.CANCELLED
            """)
    List<OccupationBooking> findOccupationBookings(
            @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    interface OccupationBooking {
        Long getRoomId();
        LocalDateTime getStartTime();
        LocalDateTime getEndTime();
        BookingStatus getStatus();
    }

    /** Statuts qui bloquent une salle : une demande en attente bloque aussi le créneau. */
    List<BookingStatus> ACTIVE_STATUSES = List.of(BookingStatus.PENDING, BookingStatus.CONFIRMED);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from Booking b
            where (:roomId is null or b.room.id = :roomId)
              and b.startTime < :end and b.endTime > :start
              and b.status in :statuses
            order by b.id
            """)
    List<Booking> lockBookingsForClosure(@Param("roomId") Long roomId,
                                         @Param("start") LocalDateTime start,
                                         @Param("end") LocalDateTime end,
                                         @Param("statuses") Collection<BookingStatus> statuses);

    String FUTURE_ROOM_BOOKINGS = """
            select b from Booking b
            where b.room.id = :roomId and b.startTime > :now and b.status in :statuses
            order by b.id
            """;

    @Query(FUTURE_ROOM_BOOKINGS)
    List<Booking> findFutureRoomBookings(
            @Param("roomId") Long roomId, @Param("now") LocalDateTime now,
            @Param("statuses") Collection<BookingStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(FUTURE_ROOM_BOOKINGS)
    List<Booking> lockFutureRoomBookings(
            @Param("roomId") Long roomId, @Param("now") LocalDateTime now,
            @Param("statuses") Collection<BookingStatus> statuses);

    @Query("select b.room.id from Booking b where b.id = :id")
    Optional<Long> findRoomIdByBookingId(@Param("id") Long id);

    @EntityGraph(attributePaths = {"room", "room.building", "user"})
    Slice<Booking> findByStatusAndStartTimeAfterOrderByStartTimeAscIdAsc(
            BookingStatus status, LocalDateTime now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select b.id from Booking b
            where b.seriesId = :seriesId and b.user.id = :userId
            order by b.id
            """)
    List<Long> findSeriesBookingIds(@Param("seriesId") String seriesId, @Param("userId") Long userId);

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

    /** SC-39 : même contrôle, en ignorant la réservation que l'on est en train de déplacer. */
    @Query("""
            select count(b) > 0 from Booking b
            where b.room.id = :roomId
              and b.id <> :excludedId
              and b.status in :statuses
              and b.startTime < :end
              and b.endTime > :start
            """)
    boolean existsOverlapExcluding(@Param("roomId") Long roomId,
                                   @Param("start") LocalDateTime start,
                                   @Param("end") LocalDateTime end,
                                   @Param("statuses") Collection<BookingStatus> statuses,
                                   @Param("excludedId") Long excludedId);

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

    @Query("""
            select b from Booking b
            join fetch b.user
            where b.room.id = :roomId
              and b.status in :statuses
              and b.startTime < :end
              and b.endTime > :start
            order by b.startTime, b.id
            """)
    List<Booking> findRoomBookingsOverlapping(@Param("roomId") Long roomId,
                                              @Param("start") LocalDateTime start,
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

    /** SC-62 : réservations confirmées commencées avant :limit (début + 15 min) et sans confirmation de présence. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select b from Booking b
            where b.status = ma.ensak.smartcampus.model.BookingStatus.CONFIRMED
              and b.checkedInAt is null
              and b.startTime <= :limit
              and b.endTime > :now
            order by b.id
            """)
    List<Booking> findNoShows(@Param("limit") LocalDateTime limit, @Param("now") LocalDateTime now);

    /** SC-63 : réservations confirmées pas encore terminées, pour l'export .ics. */
    @Query("""
            select b from Booking b
            join fetch b.room r
            join fetch r.building
            where b.user.id = :userId
              and b.status = ma.ensak.smartcampus.model.BookingStatus.CONFIRMED
              and b.endTime > :now
            order by b.startTime asc
            """)
    List<Booking> findUpcomingConfirmed(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    /** SC-40 : séances d'une série appartenant à un utilisateur. */
    List<Booking> findBySeriesIdAndUserId(String seriesId, Long userId);
}
