/**
 * Transaction module: initial deposit, deposit, withdrawal, transfer and transaction history.
 * <p>
 * Every money movement runs inside one database transaction, so either all of its changes
 * are saved or none are. Failed attempts are recorded in a separate transaction so they stay
 * in the history even though the money movement itself is rolled back.
 */
package com.example.banking.transaction;
