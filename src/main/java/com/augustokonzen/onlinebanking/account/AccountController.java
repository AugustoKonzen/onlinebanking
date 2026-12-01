package com.augustokonzen.onlinebanking.account;

import com.augustokonzen.onlinebanking.transfer.MovementPageResponse;
import com.augustokonzen.onlinebanking.transfer.MovementQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Contas")
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final MovementQueryService movementQueryService;

    public AccountController(AccountService accountService, MovementQueryService movementQueryService) {
        this.accountService = accountService;
        this.movementQueryService = movementQueryService;
    }

    @Operation(summary = "Cadastra uma conta")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@Valid @RequestBody AccountRequest request) {
        return accountService.create(request.name(), request.initialBalance());
    }

    @Operation(summary = "Lista as contas")
    @GetMapping
    public List<AccountResponse> list() {
        return accountService.list();
    }

    @Operation(summary = "Consulta uma conta")
    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable Long id) {
        return accountService.getById(id);
    }

    @Operation(summary = "Consulta o extrato de uma conta")
    @GetMapping("/{id}/movements")
    public MovementPageResponse movements(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return movementQueryService.list(id, page, size);
    }
}
