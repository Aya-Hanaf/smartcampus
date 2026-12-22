package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.CurrentUserResponse;
import ma.ensak.smartcampus.exception.InvalidCredentialsException;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SC-54 : consulter et modifier son propre profil. */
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

    private User findUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(InvalidCredentialsException::new);
    }

    private static CurrentUserResponse toResponse(User user) {
        return new CurrentUserResponse(user.getEmail(), user.getFullName(), user.getRole());
    }
}