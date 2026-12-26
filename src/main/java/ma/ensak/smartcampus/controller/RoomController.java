package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.dto.RoomFilterParams;
import ma.ensak.smartcampus.dto.RoomResponseDto;
import ma.ensak.smartcampus.dto.RoomScheduleResponse;
import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.service.RoomScheduleService;
import ma.ensak.smartcampus.service.RoomService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * API REST des salles.
 * GET /api/rooms : recherche des salles avec filtres optionnels.
 * GET /api/rooms/{id} : fiche détaillée d'une salle.
 * GET /api/rooms/{id}/schedule : occupation de la semaine contenant la date weekStart (facultative).
 *
 * <p>Exemples de requêtes :</p>
 * <pre>
 *   GET /api/rooms
 *   GET /api/rooms?capacity=30
 *   GET /api/rooms?minCapacity=20&amp;equipment=Projecteur,Ordinateur%20portable
 *   GET /api/rooms?type=LABORATORY
 *   GET /api/rooms?building=1
 *   GET /api/rooms?keyword=TD
 *   GET /api/rooms?start=2026-12-16T10:00&amp;end=2026-12-16T12:00
 * </pre>
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;
    private final RoomScheduleService roomScheduleService;

    public RoomController(RoomService roomService, RoomScheduleService roomScheduleService) {
        this.roomService = roomService;
        this.roomScheduleService = roomScheduleService;
    }

    @GetMapping("/{id}")
    public RoomResponseDto getRoom(@PathVariable Long id) {
        return roomService.findById(id);
    }

    @GetMapping("/{id}/schedule")
    public RoomScheduleResponse getRoomSchedule(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            Authentication authentication
    ) {
        if (weekStart != null && (weekStart.getYear() < 1 || weekStart.getYear() > 9999)) {
            throw new InvalidRequestException("La date du planning doit être au format AAAA-MM-JJ.");
        }
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
        return roomScheduleService.getWeek(id, weekStart, isAdmin);
    }

    @GetMapping
    public List<RoomResponseDto> searchRooms(
            @RequestParam(required = false) Integer capacity,
            @RequestParam(required = false) Integer minCapacity,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long building,
            @RequestParam(required = false) List<String> equipment,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end
    ) {
        if (minCapacity != null && minCapacity < 1) {
            throw new InvalidRequestException("La capacité minimale doit être d'au moins une place.");
        }
        if ((start == null) != (end == null)) {
            throw new InvalidRequestException("Renseignez le début et la fin du créneau.");
        }
        LocalDateTime slotStart = parseSlotDateTime(start);
        LocalDateTime slotEnd = parseSlotDateTime(end);
        if (slotStart != null && !slotEnd.isAfter(slotStart)) {
            throw new InvalidRequestException("La fin du créneau doit être après le début.");
        }

        RoomType roomType = parseRoomType(type);
        return roomService.findAllWithFilters(
                new RoomFilterParams(capacity, minCapacity, roomType, building, equipment, keyword, slotStart, slotEnd)
        );
    }

    private LocalDateTime parseSlotDateTime(String value) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException ex) {
            throw new InvalidRequestException("Le créneau doit utiliser des dates et heures locales au format ISO (ex. 2026-12-16T10:00).");
        }
    }

    /**
     * Convertit la chaîne de requête en enum RoomType.
     * Accepte les noms en majuscules ou minuscules (ex. "LABORATORY", "laboratory", "laboratoire").
     */
    private RoomType parseRoomType(String type) {
        if (type == null || type.isBlank()) {
            return null;
        }
        try {
            return RoomType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            // Tentative de correspondance avec un alias français
            String lower = type.trim().toLowerCase();
            if ("td".equals(lower) || "travaux dirigés".equals(lower) || "travauxdirigés".equals(lower)) {
                return RoomType.TD;
            }
            if ("salle de travail".equals(lower) || "work".equals(lower)) {
                return RoomType.WORK;
            }
            if ("laboratoire".equals(lower) || "lab".equals(lower) || "laboratory".equals(lower)) {
                return RoomType.LABORATORY;
            }
            if ("amphithéâtre".equals(lower) || "amphi".equals(lower) || "amphitheater".equals(lower)) {
                return RoomType.AMPHITHEATER;
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Type de salle invalide : '" + type + "'. Valeurs attendues : TD, WORK, LABORATORY, AMPHITHEATER."
            );
        }
    }
}

