package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.FavoriteRoom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FavoriteRoomRepository extends JpaRepository<FavoriteRoom, Long> {
    @Query("""
            select f.room.id from FavoriteRoom f
            where f.user.id = :userId
            order by f.room.id
            """)
    List<Long> findRoomIdsByUserId(@Param("userId") Long userId);

    boolean existsByUser_IdAndRoom_Id(Long userId, Long roomId);

    void deleteByUser_IdAndRoom_Id(Long userId, Long roomId);
}
