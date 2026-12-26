package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import ma.ensak.smartcampus.dto.BookingDecisionRequest;
import ma.ensak.smartcampus.dto.BookingResponse;
import ma.ensak.smartcampus.service.AdminBookingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/bookings")
public class AdminBookingController {
    private final AdminBookingService bookings;

    public AdminBookingController(AdminBookingService bookings) {
        this.bookings = bookings;
    }

    @GetMapping("/pending")
    public AdminBookingService.PendingPage pending(@RequestParam(defaultValue = "0") int page) {
        return bookings.pending(page);
    }

    @PatchMapping("/{id}/decision")
    public BookingResponse decide(@PathVariable Long id,
                                  @Valid @RequestBody BookingDecisionRequest request) {
        return bookings.decide(id, request);
    }
}
