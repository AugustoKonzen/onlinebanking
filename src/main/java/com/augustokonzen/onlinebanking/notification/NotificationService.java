package com.augustokonzen.onlinebanking.notification;

import com.augustokonzen.onlinebanking.transfer.TransferCompletedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationWriter notificationWriter;

    public NotificationService(NotificationWriter notificationWriter) {
        this.notificationWriter = notificationWriter;
    }

    public void notifyParticipants(TransferCompletedEvent event) {
        try {
            notificationWriter.write(event);
            log.info("Notificações registradas para a transferência {}", event.transferId());
        } catch (RuntimeException exception) {
            log.error("Falha ao notificar a transferência {}", event.transferId(), exception);
        }
    }
}
