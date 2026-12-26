package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.Closure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ClosureRepository extends JpaRepository<Closure, Long> {
    @Query("""
            select c from Closure c left join fetch c.room
            order by c.start desc, c.id desc
            """)
    List<Closure> findForAdmin();

    @Query("""
            select count(c) > 0 from Closure c
            where (c.room is null or c.room.id = :roomId)
              and c.start < :end and c.end > :start
            """)
    boolean blocks(@Param("roomId") Long roomId, @Param("start") LocalDateTime start,
                   @Param("end") LocalDateTime end);

    @Query("""
            select c from Closure c left join fetch c.room
            where c.start < :end and c.end > :start
            """)
    List<Closure> findOverlapping(@Param("start") LocalDateTime start,
                                  @Param("end") LocalDateTime end);
}
