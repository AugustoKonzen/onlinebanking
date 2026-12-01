package com.augustokonzen.onlinebanking.notification;

import com.augustokonzen.onlinebanking.shared.AsyncConfig;
import com.augustokonzen.onlinebanking.transfer.TransferCompletedEvent;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.concurrent.Executor;

@Component
public class TransferNotificationListener {

    private final NotificationService notificationService;
    private final Executor notificationExecutor;

    public TransferNotificationListener(
            NotificationService notificationService,
            @Qualifier(AsyncConfig.NOTIFICATION_EXECUTOR) Executor notificationExecutor) {
        this.notificationService = notificationService;
        this.notificationExecutor = notificationExecutor;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTransferCompleted(TransferCompletedEvent event) {
        notificationExecutor.execute(() -> notificationService.notifyParticipants(event));
    }
}
