package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.AuditEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    List<AuditEvent> findByUser_EmailAndType(String email, String type);

    @Query("""
            select e from AuditEvent e left join fetch e.user
            where (:type is null or e.type = :type)
            order by e.at desc, e.id desc
            """)
    Slice<AuditEvent> findSecurityEvents(@Param("type") String type, Pageable pageable);
}
