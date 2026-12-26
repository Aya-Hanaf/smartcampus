package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import ma.ensak.smartcampus.dto.RoomResponseDto;
import ma.ensak.smartcampus.dto.RoomWriteRequest;
import ma.ensak.smartcampus.service.AdminRoomService;
import ma.ensak.smartcampus.service.AdminRoomService.AffectedBooking;
import ma.ensak.smartcampus.service.AdminRoomService.FormOptions;
import ma.ensak.smartcampus.service.AdminRoomService.RoomEntry;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/rooms")
public class AdminRoomController {
    private final AdminRoomService rooms;

    public AdminRoomController(AdminRoomService rooms) {
        this.rooms = rooms;
    }

    @GetMapping
    public List<RoomEntry> list() {
        return rooms.list();
    }

    @GetMapping("/options")
    public FormOptions options() {
        return rooms.options();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoomResponseDto create(@Valid @RequestBody RoomWriteRequest input) {
        return rooms.create(input);
    }

    @PatchMapping("/{id}")
    public RoomResponseDto update(@PathVariable Long id, @Valid @RequestBody RoomWriteRequest input) {
        return rooms.update(id, input);
    }

    @GetMapping("/{id}/deactivation-preview")
    public List<AffectedBooking> previewDeactivation(@PathVariable Long id) {
        return rooms.previewDeactivation(id);
    }

    @PostMapping("/{id}/deactivate")
    public List<AffectedBooking> deactivate(@PathVariable Long id, @RequestBody List<AffectedBooking> expected) {
        return rooms.deactivate(id, expected);
    }
}
