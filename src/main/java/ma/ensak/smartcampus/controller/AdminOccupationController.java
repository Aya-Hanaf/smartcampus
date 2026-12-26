package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.service.OccupationCsv;
import ma.ensak.smartcampus.service.OccupationService;
import ma.ensak.smartcampus.service.OccupationService.Report;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin")
public class AdminOccupationController {
    private final OccupationService occupation;

    public AdminOccupationController(OccupationService occupation) {
        this.occupation = occupation;
    }

    @GetMapping("/occupation")
    public Report report(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return occupation.report(from, to);
    }

    @GetMapping("/occupation/export")
    public ResponseEntity<byte[]> export(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return csv(OccupationCsv.write(occupation.report(from, to)), from, to);
    }

    @GetMapping("/stats/occupancy.csv")
    public ResponseEntity<byte[]> exportRooms(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return csv(OccupationCsv.writeRoomsForExcel(occupation.report(from, to)), from, to);
    }

    private ResponseEntity<byte[]> csv(String content, LocalDate from, LocalDate to) {
        String filename = "occupation-" + from + "-" + to + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(content.getBytes(StandardCharsets.UTF_8));
    }
}
