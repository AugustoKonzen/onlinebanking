package com.augustokonzen.onlinebanking.account;

import com.augustokonzen.onlinebanking.auth.AuthService;
import com.augustokonzen.onlinebanking.auth.CustomerAccess;
import com.augustokonzen.onlinebanking.transfer.MovementPageResponse;
import com.augustokonzen.onlinebanking.transfer.MovementQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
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
    private final AuthService authService;
    private final CustomerAccess customerAccess;

    public AccountController(
            AccountService accountService,
            MovementQueryService movementQueryService,
            AuthService authService,
            CustomerAccess customerAccess) {
        this.accountService = accountService;
        this.movementQueryService = movementQueryService;
        this.authService = authService;
        this.customerAccess = customerAccess;
    }

    @Operation(summary = "Cadastra uma conta e o usuário que entra nela")
    @SecurityRequirements
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@Valid @RequestBody AccountRequest request) {
        return authService.register(
                request.name(),
                request.initialBalance(),
                request.username(),
                request.password());
    }

    @Operation(summary = "Lista id e nome das contas, sem saldo")
    @GetMapping
    public List<AccountDirectoryResponse> list() {
        return accountService.list().stream()
                .map(AccountDirectoryResponse::from)
                .toList();
    }

    @Operation(summary = "Consulta a conta autenticada, com saldo")
    @GetMapping("/me")
    public AccountResponse me() {
        return accountService.getById(customerAccess.currentAccountId());
    }

    @Operation(summary = "Consulta a própria conta, com saldo")
    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable Long id) {
        customerAccess.requireAccount(id);
        return accountService.getById(id);
    }

    @Operation(summary = "Consulta o extrato da própria conta")
    @GetMapping("/{id}/movements")
    public MovementPageResponse movements(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        customerAccess.requireAccount(id);
        return movementQueryService.list(id, page, size);
    }
}
