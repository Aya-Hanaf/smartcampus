package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.exception.UserNotFoundException;
import ma.ensak.smartcampus.model.FavoriteRoom;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.FavoriteRoomRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FavoriteRoomService {
    private final FavoriteRoomRepository favorites;
    private final UserRepository users;
    private final RoomRepository rooms;

    public FavoriteRoomService(FavoriteRoomRepository favorites, UserRepository users, RoomRepository rooms) {
        this.favorites = favorites;
        this.users = users;
        this.rooms = rooms;
    }

    @Transactional(readOnly = true)
    public List<FavoriteRoomResponse> list(String email) {
        User user = users.findByEmailIgnoreCase(email).orElseThrow(UserNotFoundException::new);
        return favorites.findRoomIdsByUserId(user.getId()).stream()
                .map(FavoriteRoomResponse::new)
                .toList();
    }

    @Transactional
    public void add(String email, Long roomId) {
        User user = lockUser(email);
        if (favorites.existsByUser_IdAndRoom_Id(user.getId(), roomId)) {
            return;
        }
        var room = rooms.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));
        favorites.save(new FavoriteRoom(user, room));
    }

    @Transactional
    public void remove(String email, Long roomId) {
        User user = lockUser(email);
        favorites.deleteByUser_IdAndRoom_Id(user.getId(), roomId);
    }

    private User lockUser(String email) {
        return users.findByEmailForUpdate(email).orElseThrow(UserNotFoundException::new);
    }

    public record FavoriteRoomResponse(Long id) {}
}
