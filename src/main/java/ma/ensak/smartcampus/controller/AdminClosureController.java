package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ma.ensak.smartcampus.service.AdminClosureService;
import ma.ensak.smartcampus.service.AdminClosureService.Created;
import ma.ensak.smartcampus.service.AdminClosureService.Entry;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin/closures")
public class AdminClosureController {
    private final AdminClosureService closures;

    public AdminClosureController(AdminClosureService closures) {
        this.closures = closures;
    }

    @GetMapping
    public List<Entry> list() {
        return closures.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Created create(@Valid @RequestBody Request request) {
        return closures.create(request.roomId(), request.start(), request.end(), request.reason());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        closures.delete(id);
    }

    public record Request(@Positive Long roomId, @NotNull LocalDateTime start,
                          @NotNull LocalDateTime end, @NotBlank @Size(max = 255) String reason) {}
}
