package com.augustokonzen.onlinebanking.account;

import com.augustokonzen.onlinebanking.shared.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "accounts")
public class Account extends AuditableEntity {

    @Column(nullable = false, length = 120)
    private String name;

    @Setter
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;
}
