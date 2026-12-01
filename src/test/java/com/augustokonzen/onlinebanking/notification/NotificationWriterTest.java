package com.augustokonzen.onlinebanking.notification;

import com.augustokonzen.onlinebanking.transfer.TransferCompletedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationWriterTest {

    private NotificationRepository notificationRepository;
    private NotificationWriter notificationWriter;

    @BeforeEach
    void setUp() {
        notificationRepository = mock(NotificationRepository.class);
        notificationWriter = new NotificationWriter(notificationRepository);
        when(notificationRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void writesOriginAndDestinationInAscendingAccountIdOrder() {
        notificationWriter.write(new TransferCompletedEvent(9L, 5L, 2L, new BigDecimal("10.50")));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).saveAndFlush(saved.capture());

        assertThat(saved.getAllValues()).extracting(Notification::getAccountId).containsExactly(2L, 5L);
        assertThat(saved.getAllValues()).extracting(Notification::getTransferId).containsOnly(9L);
        assertThat(saved.getAllValues().get(0).getMessage())
                .isEqualTo("Transferência 9: recebimento de 10.50 da conta 5.");
        assertThat(saved.getAllValues().get(1).getMessage())
                .isEqualTo("Transferência 9: envio de 10.50 para a conta 2.");
    }

    @Test
    void keepsOriginFirstWhenItsAccountIdIsAlreadyLower() {
        notificationWriter.write(new TransferCompletedEvent(3L, 1L, 4L, new BigDecimal("2.00")));

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).saveAndFlush(saved.capture());

        assertThat(saved.getAllValues()).extracting(Notification::getAccountId).containsExactly(1L, 4L);
        assertThat(saved.getAllValues().get(0).getMessage())
                .isEqualTo("Transferência 3: envio de 2.00 para a conta 4.");
        assertThat(saved.getAllValues().get(1).getMessage())
                .isEqualTo("Transferência 3: recebimento de 2.00 da conta 1.");
    }
}
