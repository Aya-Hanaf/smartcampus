package ma.ensak.smartcampus.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

/** SC-45 / SC-46 : e-mails des réservations, avec Spring Mail (Mailpit en développement). */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true")
public class EmailBookingNotifier implements BookingNotifier {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final JavaMailSender mailSender;
    private final String from;

    public EmailBookingNotifier(JavaMailSender mailSender,
                                @Value("${app.mail.from:SmartCampus <no-reply@smartcampus.local>}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    /** SC-45 */
    @Override
    public void sendBookingConfirmation(BookingConfirmedEvent booking) {
        send(booking.email(),
                "SmartCampus — Réservation confirmée : " + booking.roomName() + " le " + booking.date().format(DATE),
                """
                Bonjour %s,

                Votre réservation est confirmée :

                  Salle     : %s
                  Bâtiment  : %s
                  Date      : %s
                  Horaire   : %s – %s

                Pour annuler cette réservation, utilisez ce lien :
                %s

                L'équipe SmartCampus
                """.formatted(booking.fullName(), booking.roomName(), booking.buildingName(),
                        booking.date().format(DATE), booking.start().format(TIME), booking.end().format(TIME),
                        booking.cancelLink()));
    }

    /** SC-46 */
    @Override
    public void sendBookingReminder(BookingReminder reminder) {
        send(reminder.email(),
                "SmartCampus — Rappel : " + reminder.roomName() + " à " + reminder.start().format(TIME),
                """
                Bonjour %s,

                Rappel : votre réservation commence dans moins d'une heure.

                  Salle     : %s
                  Bâtiment  : %s
                  Date      : %s
                  Horaire   : %s – %s

                Vous ne pourrez pas venir ? Annulez pour libérer la salle :
                %s

                Vous pouvez désactiver ces rappels dans vos préférences.

                L'équipe SmartCampus
                """.formatted(reminder.fullName(), reminder.roomName(), reminder.buildingName(),
                        reminder.date().format(DATE), reminder.start().format(TIME), reminder.end().format(TIME),
                        reminder.cancelLink()));
    }

    // pas de try/catch : en cas d'échec, l'exception remonte et l'envoi est retenté
    private void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
    }
}