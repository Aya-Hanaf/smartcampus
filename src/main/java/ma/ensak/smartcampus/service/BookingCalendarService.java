package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.UserNotFoundException;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * SC-63 : exporte les réservations à venir au format iCalendar (RFC 5545), lisible par Google Agenda et Outlook.
 * Les heures sont converties en UTC (suffixe Z) : l'agenda les réaffiche dans le fuseau de l'utilisateur.
 */
@Service
public class BookingCalendarService {

    private static final DateTimeFormatter ICS_UTC = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");
    private static final String CRLF = "\r\n";   // la norme impose CRLF en fin de ligne

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    public BookingCalendarService(BookingRepository bookingRepository, UserRepository userRepository) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public String exportForUser(String email) {
        User user = userRepository.findByEmailIgnoreCase(email).orElseThrow(UserNotFoundException::new);
        LocalDateTime now = LocalDateTime.now();

        StringBuilder ics = new StringBuilder()
                .append("BEGIN:VCALENDAR").append(CRLF)
                .append("VERSION:2.0").append(CRLF)
                .append("PRODID:-//SmartCampus//Reservations//FR").append(CRLF)
                .append("CALSCALE:GREGORIAN").append(CRLF)
                .append("METHOD:PUBLISH").append(CRLF)
                .append("X-WR-CALNAME:SmartCampus - Mes réservations").append(CRLF);

        for (Booking booking : bookingRepository.findUpcomingConfirmed(user.getId(), now)) {
            String room = booking.getRoom().getName();
            String building = booking.getRoom().getBuilding().getName();
            ics.append("BEGIN:VEVENT").append(CRLF)
                    .append("UID:booking-").append(booking.getId()).append("@smartcampus").append(CRLF)
                    .append("DTSTAMP:").append(utc(now)).append(CRLF)
                    .append("DTSTART:").append(utc(booking.getStartTime())).append(CRLF)
                    .append("DTEND:").append(utc(booking.getEndTime())).append(CRLF)
                    .append("SUMMARY:").append(escape("Réservation " + room)).append(CRLF)
                    .append("LOCATION:").append(escape(room + ", " + building)).append(CRLF)
                    .append("END:VEVENT").append(CRLF);
        }
        return ics.append("END:VCALENDAR").append(CRLF).toString();
    }

    private static String utc(LocalDateTime local) {
        return local.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneOffset.UTC).format(ICS_UTC);
    }

    /** Échappe les caractères spéciaux du format texte iCalendar. */
    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n");
    }
}
