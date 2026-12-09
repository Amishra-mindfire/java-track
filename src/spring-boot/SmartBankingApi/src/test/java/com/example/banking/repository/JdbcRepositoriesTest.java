package com.example.banking.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.example.banking.account.model.Account;
import com.example.banking.account.model.AccountStatus;
import com.example.banking.account.model.AccountType;
import com.example.banking.account.repository.AccountRepository;
import com.example.banking.customer.model.Customer;
import com.example.banking.customer.repository.CustomerRepository;
import com.example.banking.transaction.model.Transaction;
import com.example.banking.transaction.model.TransactionStatus;
import com.example.banking.transaction.model.TransactionType;
import com.example.banking.transaction.repository.TransactionRepository;

/**
 * Runs the JDBC repositories against a real (in-memory) H2 database to check the SQL itself.
 * <p>
 * {@code @Transactional} on a test class rolls back each test's changes when the test ends,
 * so the tests do not affect each other.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JdbcRepositoriesTest {

    @Autowired
    private CustomerRepository customers;

    @Autowired
    private AccountRepository accounts;

    @Autowired
    private TransactionRepository transactions;

    @Test
    void generatedIdsHaveTheExpectedFormat() {
        assertThat(customers.nextCustomerId()).matches("CUST\\d{4}");
        assertThat(accounts.nextAccountNumber()).matches("SB\\d{8}");
        assertThat(transactions.nextTransactionId()).matches("TXN\\d{6}");
    }

    @Test
    void customerIsStoredAndUniqueEmailIsEnforcedByTheDatabase() {
        Customer customer = newCustomer("anita@example.com", "9876543210");
        customers.insert(customer);

        assertThat(customers.findById(customer.customerId())).contains(customer);
        assertThat(customers.existsByEmail("anita@example.com")).isTrue();
        assertThat(customers.existsByPhone("9876543210")).isTrue();
        assertThatThrownBy(() -> customers.insert(newCustomer("anita@example.com", "9123456789")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void accountBalanceAndStatusUpdatesAreSaved() {
        Account account = newAccount();

        accounts.updateBalanceAndStatus(account.accountNumber(), new BigDecimal("2500.00"), AccountStatus.ACTIVE);

        Account saved = accounts.findByNumberForUpdate(account.accountNumber()).orElseThrow();
        assertThat(saved.balance()).isEqualByComparingTo("2500.00");
        assertThat(saved.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(accounts.countOpenAccounts(account.customerId())).isEqualTo(1);
    }

    @Test
    void databaseRefusesNegativeBalance() {
        Account account = newAccount();

        assertThatThrownBy(() -> accounts.updateBalance(account.accountNumber(), new BigDecimal("-1.00")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void outgoingSumCountsOnlySuccessfulDebits() {
        Account account = newAccount();
        String number = account.accountNumber();
        LocalDateTime now = LocalDateTime.now();
        record(TransactionType.WITHDRAWAL, number, null, "1000.00", TransactionStatus.SUCCESS, now);
        record(TransactionType.TRANSFER, number, "SB99999999", "500.00", TransactionStatus.SUCCESS, now);
        record(TransactionType.WITHDRAWAL, number, null, "700.00", TransactionStatus.FAILED, now);
        record(TransactionType.DEPOSIT, null, number, "900.00", TransactionStatus.SUCCESS, now);

        assertThat(transactions.sumOutgoingSince(number, now.toLocalDate().atStartOfDay()))
                .isEqualByComparingTo("1500.00");
        assertThat(transactions.findByAccount(number)).hasSize(4);
    }

    private Customer newCustomer(String email, String phone) {
        return new Customer(customers.nextCustomerId(), "Anita Sharma", email, phone,
                // TIMESTAMP stores microseconds, Java keeps nanoseconds: truncate so equals() matches.
                LocalDate.of(1990, 1, 1), LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
    }

    private Account newAccount() {
        Customer customer = newCustomer("owner" + System.nanoTime() + "@example.com", "9000000000");
        customers.insert(customer);
        LocalDateTime now = LocalDateTime.now();
        Account account = new Account(accounts.nextAccountNumber(), customer.customerId(), AccountType.SAVINGS,
                new BigDecimal("0.00"), AccountStatus.PENDING_INITIAL_DEPOSIT, now, now);
        accounts.insert(account);
        return account;
    }

    private void record(TransactionType type, String from, String to, String amount,
                        TransactionStatus status, LocalDateTime at) {
        transactions.insert(new Transaction(transactions.nextTransactionId(), type, from, to,
                new BigDecimal(amount), status, null, at));
    }
}
