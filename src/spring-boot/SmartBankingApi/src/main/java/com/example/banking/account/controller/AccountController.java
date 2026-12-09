package com.example.banking.account.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.banking.account.dto.AccountResponse;
import com.example.banking.account.dto.OpenAccountRequest;
import com.example.banking.account.model.Account;
import com.example.banking.account.service.AccountService;
import com.example.banking.common.security.Caller;
import com.example.banking.common.validation.AccountNumber;
import com.example.banking.transaction.service.TransactionService;

import jakarta.validation.Valid;

/**
 * REST endpoints for accounts under {@code /api/accounts}: open, list, view, close, and the
 * staff-only freeze and unfreeze.
 * <p>
 * {@code @AccountNumber} on a path variable is checked by Spring's built-in method validation;
 * a bad value is answered with 400 before the method runs.
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private final AccountService accountService;
    private final TransactionService transactionService;

    /**
     * @param accountService     account operations
     * @param transactionService used for closing, which pays out the balance
     */
    public AccountController(AccountService accountService, TransactionService transactionService) {
        this.accountService = accountService;
        this.transactionService = transactionService;
    }

    /**
     * Opens a new account in {@code PENDING_INITIAL_DEPOSIT} status.
     *
     * @param caller  the logged-in customer
     * @param request the account type
     * @return 201 Created with the pending account and a {@code Location} header
     */
    @PostMapping
    public ResponseEntity<AccountResponse> openAccount(Caller caller, @Valid @RequestBody OpenAccountRequest request) {
        Account account = accountService.openAccount(caller, request.accountType());
        return ResponseEntity.created(URI.create("/api/accounts/" + account.accountNumber()))
                .body(AccountResponse.from(account));
    }

    /**
     * @param caller the logged-in customer
     * @return the caller's accounts
     */
    @GetMapping
    public List<AccountResponse> getMyAccounts(Caller caller) {
        return accountService.getMyAccounts(caller).stream().map(AccountResponse::from).toList();
    }

    /**
     * @param caller        the logged-in user (owner or staff)
     * @param accountNumber account to view
     * @return the account with its balance and status
     */
    @GetMapping("/{accountNumber}")
    public AccountResponse getAccount(Caller caller, @PathVariable @AccountNumber String accountNumber) {
        return AccountResponse.from(accountService.viewAccount(caller, accountNumber));
    }

    /**
     * Closes an account, paying out any remaining balance.
     *
     * @param caller        the owner
     * @param accountNumber account to close
     * @return the closed account
     */
    @PostMapping("/{accountNumber}/close")
    public AccountResponse closeAccount(Caller caller, @PathVariable @AccountNumber String accountNumber) {
        return AccountResponse.from(transactionService.closeAccount(caller, accountNumber));
    }

    /**
     * Staff action: blocks all transactions on an active account.
     *
     * @param accountNumber account to freeze
     * @return the frozen account
     */
    @PostMapping("/{accountNumber}/freeze")
    public AccountResponse freeze(@PathVariable @AccountNumber String accountNumber) {
        return AccountResponse.from(accountService.freezeAccount(accountNumber));
    }

    /**
     * Staff action: re-activates a frozen account.
     *
     * @param accountNumber account to unfreeze
     * @return the active account
     */
    @PostMapping("/{accountNumber}/unfreeze")
    public AccountResponse unfreeze(@PathVariable @AccountNumber String accountNumber) {
        return AccountResponse.from(accountService.unfreezeAccount(accountNumber));
    }
}
