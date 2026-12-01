package com.augustokonzen.onlinebanking.transfer;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Transferências")
@Validated
@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @Operation(summary = "Transfere valor entre duas contas")
    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "A chave de idempotência é obrigatória.")
            @Size(max = 80, message = "A chave de idempotência deve ter no máximo 80 caracteres.")
            String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        TransferResult result = transferService.transfer(new TransferCommand(
                idempotencyKey,
                request.fromAccountId(),
                request.toAccountId(),
                request.amount()));
        if (result.created()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(result.transfer());
        }
        return ResponseEntity.ok(result.transfer());
    }

    @Operation(summary = "Consulta uma transferência")
    @GetMapping("/{id}")
    public TransferResponse get(@PathVariable Long id) {
        return transferService.getById(id);
    }
}
