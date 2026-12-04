package com.personalfinance.placeholder.notification.ownership

import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountOwnershipMatcherTest {

    private val matcher = AccountOwnershipMatcher()

    private val seaBankVerified = AccountOwnershipIdentifier(
        id = "own-seabank",
        accountId = "acc-seabank",
        institutionName = "SeaBank",
        ownerName = "Budi Santoso",
        accountIdentifier = "901234567890",
        maskedIdentifier = "****7890",
        alias = "Tabungan SeaBank",
        isVerified = true,
        createdAt = 100L,
        updatedAt = 100L
    )

    private val bcaSecondVerified = AccountOwnershipIdentifier(
        id = "own-bca-2",
        accountId = "acc-bca-2",
        institutionName = "BCA",
        ownerName = "Budi Santoso",
        accountIdentifier = "5432109876",
        maskedIdentifier = "****9876",
        alias = "BCA Tabungan",
        isVerified = true,
        createdAt = 100L,
        updatedAt = 100L
    )

    @Test
    fun `exact verified account identifier returns HIGH confidence`() {
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = "901234567890",
            recipientName = "Budi Santoso",
            ownedIdentifiers = listOf(seaBankVerified),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.HIGH, result.confidence)
        assertEquals("acc-seabank", result.matchedAccountId)
    }

    @Test
    fun `exact verified masked identifier with matching institution returns HIGH confidence`() {
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = "****7890",
            recipientName = null,
            ownedIdentifiers = listOf(seaBankVerified),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.HIGH, result.confidence)
        assertEquals("acc-seabank", result.matchedAccountId)
    }

    @Test
    fun `matching institution with different account identifier returns LOW confidence`() {
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = "901999999999",
            recipientName = "Andi Wijaya",
            ownedIdentifiers = listOf(seaBankVerified),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.LOW, result.confidence)
        assertNull(result.matchedAccountId)
    }

    @Test
    fun `matching owner name only without account identifier returns MEDIUM confidence`() {
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = null,
            recipientName = "Budi Santoso",
            ownedIdentifiers = listOf(seaBankVerified),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.MEDIUM, result.confidence)
        assertEquals("acc-seabank", result.matchedAccountId)
    }

    @Test
    fun `missing destination identifier and recipient returns LOW confidence`() {
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = null,
            recipientName = null,
            ownedIdentifiers = listOf(seaBankVerified),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.LOW, result.confidence)
        assertNull(result.matchedAccountId)
    }

    @Test
    fun `partial masked match without exact registered mask returns MEDIUM confidence`() {
        val fullOnly = seaBankVerified.copy(maskedIdentifier = null)
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = "****7890",
            recipientName = null,
            ownedIdentifiers = listOf(fullOnly),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.MEDIUM, result.confidence)
        assertEquals("acc-seabank", result.matchedAccountId)
    }

    @Test
    fun `multiple matching owned accounts downgrade confidence to MEDIUM`() {
        val duplicateSuffix = bcaSecondVerified.copy(
            id = "own-bca-3",
            accountId = "acc-bca-3",
            institutionName = "SeaBank",
            accountIdentifier = "888800007890",
            maskedIdentifier = "****7890"
        )
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = "****7890",
            recipientName = null,
            ownedIdentifiers = listOf(seaBankVerified, duplicateSuffix),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.MEDIUM, result.confidence)
        assertNull(result.matchedAccountId)
    }

    @Test
    fun `unverified account identifier never returns HIGH confidence`() {
        val unverified = seaBankVerified.copy(isVerified = false)
        val result = matcher.match(
            destinationInstitution = "SeaBank",
            destinationIdentifier = "901234567890",
            recipientName = "Budi Santoso",
            ownedIdentifiers = listOf(unverified),
            excludeAccountId = "acc-bca-1"
        )
        assertEquals(OwnershipConfidence.MEDIUM, result.confidence)
        assertEquals("acc-seabank", result.matchedAccountId)
    }
}

