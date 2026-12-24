package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.CurrentUserResponse;
import ma.ensak.smartcampus.dto.NotificationPreferences;
import ma.ensak.smartcampus.exception.InvalidCredentialsException;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SC-54 : consulter et modifier son propre profil. SC-46 : ses préférences de notification. */
@Service
public class UserProfileService {

    private final UserRepository userRepository;

    public UserProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getProfile(String email) {
        return toResponse(findUser(email));
    }

    /** Ne modifie que le nom complet : l'e-mail et le rôle ne changent jamais ici. */
    @Transactional
    public CurrentUserResponse updateFullName(String email, String fullName) {
        User user = findUser(email);
        user.setFullName(fullName.trim());
        return toResponse(userRepository.save(user));
    }

    /** SC-46 */
    @Transactional(readOnly = true)
    public NotificationPreferences getPreferences(String email) {
        return new NotificationPreferences(findUser(email).isBookingRemindersEnabled());
    }

    /** SC-46 : activer ou désactiver les rappels avant les réservations. */
    @Transactional
    public NotificationPreferences updatePreferences(String email, boolean bookingReminders) {
        User user = findUser(email);
        user.setBookingRemindersEnabled(bookingReminders);
        userRepository.save(user);
        return new NotificationPreferences(user.isBookingRemindersEnabled());
    }

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(InvalidCredentialsException::new);
    }

    private static CurrentUserResponse toResponse(User user) {
        return new CurrentUserResponse(user.getEmail(), user.getFullName(), user.getRole());
    }
}