package ma.ensak.smartcampus.model;

import jakarta.persistence.*;

@Entity
@Table(name = "favorite_rooms", uniqueConstraints = @UniqueConstraint(
        name = "uk_favorite_room_user_room", columnNames = {"user_id", "room_id"}))
public class FavoriteRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    protected FavoriteRoom() {}

    public FavoriteRoom(User user, Room room) {
        this.user = user;
        this.room = room;
    }
}
