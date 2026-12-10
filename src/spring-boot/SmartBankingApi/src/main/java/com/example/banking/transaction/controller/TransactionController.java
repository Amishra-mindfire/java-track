package com.example.banking.transaction.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.banking.common.security.Caller;
import com.example.banking.common.validation.AccountNumber;
import com.example.banking.transaction.dto.AmountRequest;
import com.example.banking.transaction.dto.TransactionResponse;
import com.example.banking.transaction.dto.TransferRequest;
import com.example.banking.transaction.service.TransactionService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * REST endpoints for money movements and history.
 * <pre>
 * POST /api/accounts/{n}/initial-deposit   activate a pending account
 * POST /api/accounts/{n}/deposit
 * POST /api/accounts/{n}/withdraw
 * POST /api/transfers
 * GET  /api/accounts/{n}/transactions
 * </pre>
 * Money movements need the CUSTOMER role ({@code @PreAuthorize}); the history is open to the owner
 * and to staff, which the service checks.
 * <p>
 * Every movement answers with the recorded transaction. A movement refused by a bank rule is
 * answered with an error (and also kept in the history as FAILED).
 */
@RestController
@RequestMapping("/api")
@Tag(name = "4. Transactions", description = "Deposits, withdrawals, transfers and history")
public class TransactionController {

    private final TransactionService transactionService;

    /**
     * @param transactionService money movements and history
     */
    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    /**
     * @param caller        the owner
     * @param accountNumber pending account to fund
     * @param request       the amount; at least the account type's minimum balance
     * @return the recorded transaction
     */
    @PostMapping("/accounts/{accountNumber}/initial-deposit")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Make the initial deposit that activates a pending account (at least the type's minimum balance)")
    public TransactionResponse initialDeposit(Caller caller, @PathVariable @AccountNumber String accountNumber,
                                              @Valid @RequestBody AmountRequest request) {
        return TransactionResponse.from(transactionService.makeInitialDeposit(caller, accountNumber, request.amount()));
    }

    /**
     * @param caller        the owner
     * @param accountNumber active account to credit
     * @param request       the amount
     * @return the recorded transaction
     */
    @PostMapping("/accounts/{accountNumber}/deposit")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Deposit into an active account")
    public TransactionResponse deposit(Caller caller, @PathVariable @AccountNumber String accountNumber,
                                       @Valid @RequestBody AmountRequest request) {
        return TransactionResponse.from(transactionService.deposit(caller, accountNumber, request.amount()));
    }

    /**
     * @param caller        the owner
     * @param accountNumber active account to debit
     * @param request       the amount
     * @return the recorded transaction
     */
    @PostMapping("/accounts/{accountNumber}/withdraw")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Withdraw, keeping the minimum balance and the daily limit")
    public TransactionResponse withdraw(Caller caller, @PathVariable @AccountNumber String accountNumber,
                                        @Valid @RequestBody AmountRequest request) {
        return TransactionResponse.from(transactionService.withdraw(caller, accountNumber, request.amount()));
    }

    /**
     * @param caller  owner of the source account
     * @param request source, destination and amount
     * @return the recorded transaction
     */
    @PostMapping("/transfers")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Transfer from one of my accounts to any active account")
    public TransactionResponse transfer(Caller caller, @Valid @RequestBody TransferRequest request) {
        return TransactionResponse.from(transactionService.transfer(caller, request.fromAccount(),
                request.toAccount(), request.amount()));
    }

    /**
     * @param caller        the owner, or staff
     * @param accountNumber account to look up
     * @return the account's transactions, newest first
     */
    @GetMapping("/accounts/{accountNumber}/transactions")
    @Operation(summary = "Transaction history, newest first, including failed attempts (owner or staff)")
    public List<TransactionResponse> history(Caller caller, @PathVariable @AccountNumber String accountNumber) {
        return transactionService.getHistory(caller, accountNumber).stream().map(TransactionResponse::from).toList();
    }
}
