package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.NotificationListResponse;
import ma.ensak.smartcampus.dto.NotificationResponse;
import ma.ensak.smartcampus.exception.InvalidCredentialsException;
import ma.ensak.smartcampus.model.Notification;
import ma.ensak.smartcampus.model.NotificationType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.NotificationRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * SC-64 : notifications dans l'application (icône cloche).
 * notify(...) est appelé par chaque événement qui envoie aussi un e-mail (SC-45, SC-46, SC-47).
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /** Crée une notification non lue (dans la transaction de l'appelant, s'il y en a une). */
    @Transactional
    public void notify(String email, NotificationType type, String title, String message, Long bookingId) {
        userRepository.findByEmailIgnoreCase(email).ifPresent(user ->
                notificationRepository.save(new Notification(user, type, title, message, bookingId)));
    }

    @Transactional(readOnly = true)
    public NotificationListResponse myNotifications(String email) {
        User user = findUser(email);
        List<NotificationResponse> notifications = notificationRepository
                .findByUserIdOrderByCreatedAtDescIdDesc(user.getId()).stream()
                .map(NotificationResponse::from)
                .toList();
        return new NotificationListResponse(notificationRepository.countByUserIdAndReadFalse(user.getId()),
                notifications);
    }

    /** Marque comme lues les notifications données (ou toutes si ids est vide), puis renvoie la liste à jour. */
    @Transactional
    public NotificationListResponse markAsRead(String email, List<Long> ids) {
        User user = findUser(email);
        if (ids == null || ids.isEmpty()) {
            notificationRepository.markAllRead(user.getId());
        } else {
            notificationRepository.markRead(user.getId(), ids);   // les ids d'un autre utilisateur sont ignorés
        }
        return myNotifications(email);
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow(InvalidCredentialsException::new);
    }
}