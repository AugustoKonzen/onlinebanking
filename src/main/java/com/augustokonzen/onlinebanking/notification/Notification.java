package com.augustokonzen.onlinebanking.notification;

import com.augustokonzen.onlinebanking.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications")
public class Notification extends AuditableEntity {

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "transfer_id", nullable = false)
    private Long transferId;

    @Column(nullable = false, length = 500)
    private String message;

    protected Notification() {
    }

    public Notification(Long accountId, Long transferId, String message) {
        this.accountId = accountId;
        this.transferId = transferId;
        this.message = message;
    }

    public Long getAccountId() {
        return accountId;
    }

    public Long getTransferId() {
        return transferId;
    }

    public String getMessage() {
        return message;
    }
}
