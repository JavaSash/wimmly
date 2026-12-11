package ru.wimme.logic.model.transaction

import java.time.Instant

data class TransactionSearchRq(
    /**
     * For search trx
     */
    val type: TransactionType?,
    val userId: String,
    /**
     * For search trx
     */
    val category: String?,
    val limit: Int,
    /**
     * Only for search before delete
     */
    val displayId: Long?,
    val from: Instant? = null,
    val toExclusive: Instant? = null
)

data class TransactionSearchPage(val items: List<TransactionRs>, val hasNext: Boolean)
