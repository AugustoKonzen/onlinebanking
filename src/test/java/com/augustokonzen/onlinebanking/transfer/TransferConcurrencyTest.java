package com.augustokonzen.onlinebanking.transfer;

import com.augustokonzen.onlinebanking.account.Account;
import com.augustokonzen.onlinebanking.account.AccountRepository;
import com.augustokonzen.onlinebanking.notification.NotificationRepository;
import com.augustokonzen.onlinebanking.shared.InsufficientBalanceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class TransferConcurrencyTest {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
            .withStartupTimeout(Duration.ofMinutes(3));

    @DynamicPropertySource
    static void pool(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.hikari.maximum-pool-size", () -> "32");
    }

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransferRepository transferRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void preservesBalancesUnderConcurrentTransfers() throws Exception {
        List<Throwable> crossErrors = runTogether(40, index -> {
            boolean anaToBruno = index < 20;
            transferService.transfer(new TransferCommand(
                    "cross-" + UUID.randomUUID(),
                    anaToBruno ? 1L : 2L,
                    anaToBruno ? 2L : 1L,
                    new BigDecimal("10.00")));
        });
        assertThat(crossErrors).isEmpty();
        assertBalance(1L, "1000.00");
        assertBalance(2L, "500.00");
        assertBalance(3L, "250.00");

        List<Throwable> idempotencyErrors = runTogether(8, index -> transferService.transfer(
                new TransferCommand("concurrency-idem-1", 1L, 2L, new BigDecimal("1.00"))));
        assertThat(idempotencyErrors).isEmpty();
        assertThat(transferRepository.findByIdempotencyKey("concurrency-idem-1")).isPresent();
        assertBalance(1L, "999.00");
        assertBalance(2L, "501.00");

        List<Throwable> drainErrors = runTogether(40, index -> transferService.transfer(
                new TransferCommand("drain-" + UUID.randomUUID(), 3L, 1L, new BigDecimal("10.00"))));
        assertThat(drainErrors).hasSize(15);
        assertThat(drainErrors).allSatisfy(error -> assertThat(error).isInstanceOf(InsufficientBalanceException.class));
        assertBalance(1L, "1249.00");
        assertBalance(2L, "501.00");
        assertBalance(3L, "0.00");

        BigDecimal sum = accountRepository.findAll().stream()
                .map(Account::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo("1750.00");
        assertThat(accountRepository.findAll())
                .allSatisfy(account -> assertThat(account.getBalance().signum()).isGreaterThanOrEqualTo(0));
        assertThat(ledgerEntryRepository.count()).isEqualTo(transferRepository.count() * 2);
        awaitNotifications(transferRepository.count() * 2);
    }

    private void assertBalance(long accountId, String expected) {
        Account account = accountRepository.findById(accountId).orElseThrow();
        assertThat(account.getBalance()).isEqualByComparingTo(expected);
    }

    private void awaitNotifications(long expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        long actual = 0;
        while (System.nanoTime() < deadline) {
            actual = notificationRepository.count();
            if (actual == expected) {
                return;
            }
            Thread.sleep(100);
        }
        assertThat(actual).isEqualTo(expected);
    }

    private List<Throwable> runTogether(int tasks, TransferAttempt attempt) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks);
        CountDownLatch ready = new CountDownLatch(tasks);
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        try {
            for (int index = 0; index < tasks; index++) {
                int taskIndex = index;
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        if (!start.await(30, TimeUnit.SECONDS)) {
                            errors.add(new IllegalStateException("Partida da concorrência expirou."));
                            return;
                        }
                        attempt.run(taskIndex);
                    } catch (Throwable throwable) {
                        errors.add(throwable);
                    }
                });
            }
            assertThat(ready.await(30, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return errors;
        } finally {
            pool.shutdown();
            if (!pool.awaitTermination(60, TimeUnit.SECONDS)) {
                pool.shutdownNow();
                throw new AssertionError("Tarefas não terminaram em 60s. Erros coletados: " + errors);
            }
        }
    }

    @FunctionalInterface
    private interface TransferAttempt {
        void run(int index) throws Exception;
    }
}
