package com.augustokonzen.onlinebanking.account;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AccountRequest(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres.")
        String name,

        @NotNull(message = "O saldo inicial é obrigatório.")
        @DecimalMin(value = "0.00", message = "O saldo inicial não pode ser negativo.")
        @Digits(integer = 17, fraction = 2, message = "O saldo inicial deve ter no máximo duas casas decimais.")
        BigDecimal initialBalance
) {
}
