package com.personalfinance.placeholder.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionDomainTest {

    @Test(expected = IllegalArgumentException::class)
    fun `transaction rejects zero amount`() {
        Transaction(
            id = "t1",
            type = TransactionType.EXPENSE,
            amount = 0L,
            description = "Invalid",
            occurredAt = 1_000L,
            accountId = "a1",
            createdAt = 1_000L,
            updatedAt = 1_000L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `transaction rejects negative amount`() {
        Transaction(
            id = "t2",
            type = TransactionType.INCOME,
            amount = -100L,
            description = "Invalid",
            occurredAt = 1_000L,
            accountId = "a1",
            createdAt = 1_000L,
            updatedAt = 1_000L
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `transfer transaction requires transfer group and direction`() {
        Transaction(
            id = "t3",
            type = TransactionType.TRANSFER,
            amount = 50_000L,
            description = "Missing metadata",
            occurredAt = 1_000L,
            accountId = "a1",
            createdAt = 1_000L,
            updatedAt = 1_000L
        )
    }

    @Test
    fun `valid transfer transaction stores Long amount cleanly`() {
        val tx = Transaction(
            id = "t4",
            type = TransactionType.TRANSFER,
            amount = 10_000_000_000L,
            description = "BCA to SeaBank",
            occurredAt = 1_000L,
            accountId = "a1",
            transferGroupId = "grp-1",
            transferDirection = TransferDirection.OUTGOING,
            createdAt = 1_000L,
            updatedAt = 1_000L
        )
        assertEquals(10_000_000_000L, tx.amount)
    }
}

