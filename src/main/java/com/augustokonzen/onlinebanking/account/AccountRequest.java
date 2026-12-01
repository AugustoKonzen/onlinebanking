package com.augustokonzen.onlinebanking.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AccountRequest(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres.")
        String name,

        @NotNull(message = "O saldo inicial é obrigatório.")
        @DecimalMin(value = "0.00", message = "O saldo inicial não pode ser negativo.")
        @Digits(integer = 17, fraction = 2, message = "O saldo inicial deve ter no máximo duas casas decimais.")
        BigDecimal initialBalance,

        @NotBlank(message = "O usuário é obrigatório.")
        @Size(min = 3, max = 40, message = "O usuário deve ter entre 3 e 40 caracteres.")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "O usuário aceita letras, números, ponto, hífen e sublinhado.")
        String username,

        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres.")
        @Schema(format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        String password
) {
}
