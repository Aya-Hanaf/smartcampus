package ma.ensak.smartcampus.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "closures")
public class Closure {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id")
    private Room room;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime start;

    @Column(name = "end_time", nullable = false)
    private LocalDateTime end;

    @Column(nullable = false, length = 255)
    private String reason;

    protected Closure() {}

    public Closure(Room room, LocalDateTime start, LocalDateTime end, String reason) {
        this.room = room;
        this.start = start;
        this.end = end;
        this.reason = reason;
    }

    public Long getId() { return id; }
    public Room getRoom() { return room; }
    public LocalDateTime getStart() { return start; }
    public LocalDateTime getEnd() { return end; }
    public String getReason() { return reason; }
}
