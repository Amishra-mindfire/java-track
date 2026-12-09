package com.example.banking.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.IllegalTransactionStateException;

import com.example.banking.account.model.AccountType;
import com.example.banking.account.repository.AccountRepository;
import com.example.banking.account.service.AccountService;
import com.example.banking.common.security.Caller;
import com.example.banking.common.security.Role;
import com.example.banking.customer.model.Customer;
import com.example.banking.customer.service.CustomerService;
import com.example.banking.transaction.exception.MinimumBalanceException;
import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionStatus;
import com.example.banking.transaction.model.TransactionType;
import com.example.banking.transaction.service.TransactionService;

/**
 * Proves the transaction management against a real database: rollback, the independent failure
 * log, row locking under concurrency, and the guard against locking outside a transaction.
 * <p>
 * Unlike the repository test, this class is deliberately <em>not</em> {@code @Transactional}: each
 * service call must commit or roll back on its own, exactly as in production.
 */
@SpringBootTest
@ActiveProfiles("test")
class TransactionManagementTest {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionService transactionService;

    /** The real repository wrapped in a Mockito spy, so one test can make a single call fail. */
    @MockitoSpyBean
    private AccountRepository accountRepository;

    @Test
    void refusedWithdrawalIsRolledBackButItsFailureEntryIsKept() {
        Caller owner = newCustomer();
        String account = activeAccount(owner, "5000.00");

        assertThatThrownBy(() -> transactionService.withdraw(owner, account, new BigDecimal("4000.00")))
                .isInstanceOf(MinimumBalanceException.class);

        assertThat(accountService.getAccount(account).balance()).isEqualByComparingTo("5000.00");
        // The FAILED entry was written with REQUIRES_NEW, so the rollback above did not remove it.
        Transaction latest = transactionService.getHistory(owner, account).get(0);
        assertThat(latest.status()).isEqualTo(TransactionStatus.FAILED);
        assertThat(latest.type()).isEqualTo(TransactionType.WITHDRAWAL);
    }

    @Test
    void transferIsAllOrNothingWhenTheCreditFails() {
        Caller owner = newCustomer();
        String source = activeAccount(owner, "9000.00");
        String destination = activeAccount(owner, "3000.00");
        // Simulate a crash after the debit has been written: the credit to the destination fails.
        doThrow(new IllegalStateException("simulated database failure"))
                .when(accountRepository).updateBalance(eq(destination), any());

        assertThatThrownBy(() -> transactionService.transfer(owner, source, destination, new BigDecimal("1000.00")))
                .isInstanceOf(IllegalStateException.class);

        // The debit was rolled back with the rest of the transaction: no money was lost.
        assertThat(accountService.getAccount(source).balance()).isEqualByComparingTo("9000.00");
        assertThat(accountService.getAccount(destination).balance()).isEqualByComparingTo("3000.00");
        assertThat(transactionService.getHistory(owner, source))
                .noneMatch(t -> t.type() == TransactionType.TRANSFER);
    }

    @Test
    void concurrentWithdrawalsCannotBothPassTheMinimumBalanceCheck() throws Exception {
        Caller owner = newCustomer();
        String account = activeAccount(owner, "5000.00");
        // Each withdrawal is fine on its own (5,000 - 3,000 = 2,000), but not both together.
        BigDecimal amount = new BigDecimal("3000.00");

        int attempts = 4;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < attempts; i++) {
                Callable<Boolean> withdrawal = () -> {
                    start.await();
                    try {
                        transactionService.withdraw(owner, account, amount);
                        return true;
                    } catch (MinimumBalanceException ex) {
                        return false;
                    }
                };
                results.add(pool.submit(withdrawal));
            }
            start.countDown();
            int succeeded = 0;
            for (Future<Boolean> result : results) {
                succeeded += result.get() ? 1 : 0;
            }

            // Without FOR UPDATE several threads could read 5,000 and all succeed.
            assertThat(succeeded).isEqualTo(1);
            assertThat(accountService.getAccount(account).balance()).isEqualByComparingTo("2000.00");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void lockingOutsideATransactionIsRejected() {
        Caller owner = newCustomer();
        String account = activeAccount(owner, "5000.00");

        // Propagation.MANDATORY: a row lock without a transaction would be released immediately.
        assertThatThrownBy(() -> accountService.lockAccount(account))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private Caller newCustomer() {
        String suffix = Long.toString(System.nanoTime());
        String phone = "9" + ThreadLocalRandom.current().nextLong(100_000_000L, 1_000_000_000L);
        Customer customer = customerService.register("Test Customer", "tx" + suffix + "@example.com", phone,
                LocalDate.of(1990, 1, 1));
        return new Caller(customer.email(), customer.customerId(), Role.CUSTOMER);
    }

    private String activeAccount(Caller owner, String initialDeposit) {
        String number = accountService.openAccount(owner, AccountType.SAVINGS).accountNumber();
        transactionService.makeInitialDeposit(owner, number, new BigDecimal(initialDeposit));
        return number;
    }
}
