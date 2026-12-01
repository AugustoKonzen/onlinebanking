package com.augustokonzen.onlinebanking.notification;

import com.augustokonzen.onlinebanking.transfer.TransferCompletedEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class NotificationWriter {

    private final NotificationRepository notificationRepository;

    public NotificationWriter(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(TransferCompletedEvent event) {
        String amount = event.amount().toPlainString();
        List<Notification> notifications = new ArrayList<>(List.of(
                new Notification(
                        event.fromAccountId(),
                        event.transferId(),
                        "Transferência %d: envio de %s para a conta %d.".formatted(
                                event.transferId(), amount, event.toAccountId())),
                new Notification(
                        event.toAccountId(),
                        event.transferId(),
                        "Transferência %d: recebimento de %s da conta %d.".formatted(
                                event.transferId(), amount, event.fromAccountId()))
        ));
        // A FK da notificação bloqueia a conta. A mesma ordem de id evita deadlock com a transferência.
        notifications.sort(Comparator.comparing(Notification::getAccountId));
        for (Notification notification : notifications) {
            notificationRepository.saveAndFlush(notification);
        }
    }
}
