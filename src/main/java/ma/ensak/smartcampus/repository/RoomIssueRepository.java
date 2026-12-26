package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.RoomIssue;
import ma.ensak.smartcampus.model.RoomIssue.Status;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomIssueRepository extends JpaRepository<RoomIssue, Long> {
    List<RoomIssue> findByRoomIdAndStatusNotOrderByCreatedAtDescIdDesc(Long roomId, Status status);

    @EntityGraph(attributePaths = {"room", "room.building", "author"})
    Slice<RoomIssue> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
