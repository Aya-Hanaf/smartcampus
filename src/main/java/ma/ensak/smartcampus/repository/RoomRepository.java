package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface RoomRepository extends JpaRepository<Room, Long> {

    /** Filtres simples (utilisés par le service pour combiner). */
    List<Room> findByCapacity(int capacity);
    List<Room> findByType(RoomType type);
    List<Room> findByBuildingId(Long buildingId);
    List<Room> findByActiveTrue();
    List<Room> findByTypeAndActiveTrue(RoomType type);
    List<Room> findAllByOrderByNameAscIdAsc();

    @Query("""
            select r.id as roomId, r.name as roomName, r.active as active,
                   b.id as buildingId, b.name as buildingName
            from Room r join r.building b
            order by b.name, b.id, r.name, r.id
            """)
    List<OccupationRoom> findOccupationRooms();

    interface OccupationRoom {
        Long getRoomId();
        String getRoomName();
        boolean getActive();
        Long getBuildingId();
        String getBuildingName();
    }

    /** Recherche par nom (pour le filtre de nom, si besoin). */
    List<Room> findByNameContainingIgnoreCase(String keyword);
}
