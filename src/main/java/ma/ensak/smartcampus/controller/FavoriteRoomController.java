package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import ma.ensak.smartcampus.service.FavoriteRoomService;
import ma.ensak.smartcampus.service.FavoriteRoomService.FavoriteRoomResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users/me/favorites")
public class FavoriteRoomController {
    private final FavoriteRoomService favorites;

    public FavoriteRoomController(FavoriteRoomService favorites) {
        this.favorites = favorites;
    }

    @GetMapping
    public List<FavoriteRoomResponse> list(@AuthenticationPrincipal UserDetails user) {
        return favorites.list(user.getUsername());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody AddFavoriteRequest request) {
        favorites.add(user.getUsername(), request.roomId());
    }

    @DeleteMapping("/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal UserDetails user, @PathVariable Long roomId) {
        favorites.remove(user.getUsername(), roomId);
    }

    public record AddFavoriteRequest(@NotNull @Positive Long roomId) {}
}
