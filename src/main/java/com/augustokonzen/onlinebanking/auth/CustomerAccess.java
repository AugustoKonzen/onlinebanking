package com.augustokonzen.onlinebanking.auth;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CustomerAccess {

    public static final String OWN_ACCOUNT = "Você só pode consultar a sua própria conta.";
    public static final String OWN_DEBIT = "Você só pode transferir a partir da sua própria conta.";
    public static final String OWN_TRANSFER = "Você só pode consultar transferências das suas contas.";

    public Long currentAccountId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new AccessDeniedException("Autenticação necessária.");
        }
        Object accountId = jwt.getClaim("accountId");
        if (!(accountId instanceof Number number)) {
            throw new AccessDeniedException("Autenticação necessária.");
        }
        return number.longValue();
    }

    public void requireAccount(Long accountId) {
        if (!currentAccountId().equals(accountId)) {
            throw new AccessDeniedException(OWN_ACCOUNT);
        }
    }

    public void requireDebit(Long fromAccountId) {
        if (!currentAccountId().equals(fromAccountId)) {
            throw new AccessDeniedException(OWN_DEBIT);
        }
    }

    public void requireParticipant(Long fromAccountId, Long toAccountId) {
        Long currentAccountId = currentAccountId();
        if (!currentAccountId.equals(fromAccountId) && !currentAccountId.equals(toAccountId)) {
            throw new AccessDeniedException(OWN_TRANSFER);
        }
    }
}
