package com.augustokonzen.onlinebanking.notification;

import com.augustokonzen.onlinebanking.transfer.TransferCompletedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private NotificationWriter notificationWriter;
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationWriter = mock(NotificationWriter.class);
        notificationService = new NotificationService(notificationWriter);
    }

    @Test
    void recordsNotificationsForTheCompletedTransfer() {
        TransferCompletedEvent event = event();

        notificationService.notifyParticipants(event);

        verify(notificationWriter).write(event);
    }

    @Test
    void keepsTheTransferWhenNotificationFails() {
        TransferCompletedEvent event = event();
        doThrow(new IllegalStateException("banco indisponível")).when(notificationWriter).write(event);

        assertThatCode(() -> notificationService.notifyParticipants(event)).doesNotThrowAnyException();
        verify(notificationWriter).write(event);
    }

    private TransferCompletedEvent event() {
        return new TransferCompletedEvent(9L, 1L, 2L, new BigDecimal("10.00"));
    }
}
