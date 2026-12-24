package ma.ensak.smartcampus.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Tests unitaires du contenu des e-mails de réservation (SC-45, SC-47). */
class EmailBookingNotifierTest {

    private static final BookingConfirmedEvent BOOKING = new BookingConfirmedEvent(
            42L, "etudiant@ensak.ma", "Douaa Étudiante", "Salle B12", "Bâtiment A",
            LocalDate.of(2027, 1, 15), LocalTime.of(10, 0), LocalTime.of(11, 30),
            "http://localhost:5173/my-bookings?cancel=42");

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailBookingNotifier notifier =
            new EmailBookingNotifier(mailSender, "SmartCampus <no-reply@smartcampus.local>");

    private SimpleMailMessage sentMessage() {
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        return message.getValue();
    }

    private static AdminCancellationNotice cancellation(List<AlternativeRoom> alternatives) {
        return new AdminCancellationNotice(
                42L, "etudiant@ensak.ma", "Douaa Étudiante", "Salle B12", "Bâtiment A",
                LocalDate.of(2027, 1, 15), LocalTime.of(10, 0), LocalTime.of(11, 30),
                AdminCancellationNotice.Decision.CANCELLED, "Salle réquisitionnée pour un examen",
                alternatives, "http://localhost:5173/rooms");
    }

    // SC-45, critère 1 : salle, bâtiment, date, horaire et lien d'annulation
    @Test
    void emailContainsRoomBuildingDateTimeAndCancelLink() {
        notifier.sendBookingConfirmation(BOOKING);

        SimpleMailMessage message = sentMessage();
        assertThat(message.getTo()).containsExactly("etudiant@ensak.ma");
        assertThat(message.getSubject()).contains("Salle B12", "15/01/2027");
        assertThat(message.getText()).contains(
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

    // SC-47 : motif + jusqu'à trois salles proposées
    @Test
    void adminCancellationEmailContainsReasonAndAlternatives() {
        notifier.sendAdminCancellation(cancellation(List.of(
                new AlternativeRoom(1L, "Salle B13", "Bâtiment A", 20),
                new AlternativeRoom(2L, "Salle C01", "Bâtiment C", 30))));

        SimpleMailMessage message = sentMessage();
        assertThat(message.getSubject()).contains("annulée par l'administration", "Salle B12");
        assertThat(message.getText()).contains(
                "Motif : Salle réquisitionnée pour un examen",
                "Salle B13 (Bâtiment A), 20 places",
                "Salle C01 (Bâtiment C), 30 places",
                "15/01/2027",
                "10:00 – 11:30");
    }

    @Test
    void adminCancellationEmailSaysWhenNoRoomIsFree() {
        notifier.sendAdminCancellation(cancellation(List.of()));

        assertThat(sentMessage().getText())
                .contains("Aucune salle équivalente n'est libre sur ce créneau.");
    }
}