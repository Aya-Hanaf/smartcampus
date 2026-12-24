package ma.ensak.smartcampus.repository;

import ma.ensak.smartcampus.model.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** SC-64 : les notifications d'un utilisateur, de la plus récente à la plus ancienne. */
    List<Notification> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    /** SC-64 : nombre affiché sur l'icône cloche. */
    long countByUserIdAndReadFalse(Long userId);

    /** Marque toutes les notifications de l'utilisateur comme lues. */
    @Modifying(clearAutomatically = true)
    @Query("update Notification n set n.read = true where n.user.id = :userId and n.read = false")
    int markAllRead(@Param("userId") Long userId);

    /** Marque comme lues les notifications données, seulement si elles appartiennent à l'utilisateur. */
    @Modifying(clearAutomatically = true)
    @Query("update Notification n set n.read = true where n.user.id = :userId and n.id in :ids")
    int markRead(@Param("userId") Long userId, @Param("ids") Collection<Long> ids);
}