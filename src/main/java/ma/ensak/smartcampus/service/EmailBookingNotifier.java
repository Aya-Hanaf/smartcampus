package ma.ensak.smartcampus.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

/** SC-45 : e-mail de confirmation de réservation, avec Spring Mail (Mailpit en développement). */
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

    @Override
    public void sendBookingConfirmation(BookingConfirmedEvent booking) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(booking.email());
        message.setSubject("SmartCampus — Réservation confirmée : " + booking.roomName()
                + " le " + booking.date().format(DATE));
        message.setText("""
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

        // pas de try/catch ici : en cas d'échec, l'exception remonte à l'écouteur, qui retente
        mailSender.send(message);
    }
}