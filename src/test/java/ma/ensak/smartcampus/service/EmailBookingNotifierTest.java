package ma.ensak.smartcampus.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Tests unitaires de SC-45 : contenu de l'e-mail de confirmation. */
class EmailBookingNotifierTest {

    private static final BookingConfirmedEvent BOOKING = new BookingConfirmedEvent(
            42L, "etudiant@ensak.ma", "Douaa Étudiante", "Salle B12", "Bâtiment A",
            LocalDate.of(2027, 1, 15), LocalTime.of(10, 0), LocalTime.of(11, 30),
            "http://localhost:5173/my-bookings?cancel=42");

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailBookingNotifier notifier =
            new EmailBookingNotifier(mailSender, "SmartCampus <no-reply@smartcampus.local>");

    // Critère 1 : salle, bâtiment, date, horaire et lien d'annulation
    @Test
    void emailContainsRoomBuildingDateTimeAndCancelLink() {
        notifier.sendBookingConfirmation(BOOKING);

        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());

        assertThat(message.getValue().getTo()).containsExactly("etudiant@ensak.ma");
        assertThat(message.getValue().getSubject()).contains("Salle B12", "15/01/2027");
        assertThat(message.getValue().getText()).contains(
                "Douaa Étudiante",
                "Salle B12",
                "Bâtiment A",
                "15/01/2027",
                "10:00 – 11:30",
                "http://localhost:5173/my-bookings?cancel=42");
    }

    // l'échec remonte : c'est l'écouteur qui journalise et retente
    @Test
    void sendFailureIsPropagatedSoItCanBeRetried() {
        doThrow(new MailSendException("serveur SMTP indisponible"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> notifier.sendBookingConfirmation(BOOKING))
                .isInstanceOf(MailSendException.class);
    }
}