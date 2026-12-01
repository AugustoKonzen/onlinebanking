package com.augustokonzen.onlinebanking.auth;

import com.augustokonzen.onlinebanking.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "account_credentials",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_credentials_username", columnNames = "username"),
                @UniqueConstraint(name = "uk_credentials_account", columnNames = "account_id")
        }
)
public class AccountCredential extends AuditableEntity {

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 40)
    private String username;

    @Column(nullable = false, length = 60)
    private String password;
}
