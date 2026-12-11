package ru.wimme.logic.api

import org.springframework.data.domain.Pageable
import org.springframework.data.web.PageableDefault
import org.springframework.web.bind.annotation.*
import ru.wimme.logic.model.transaction.*
import ru.wimme.logic.service.TransactionService
import java.util.*

@RestController
@RequestMapping("/api/transaction")
class TransactionApi(
    private val transactionService: TransactionService
) {

    @PostMapping
    fun create(@RequestBody request: TransactionRq): TransactionRs =
        TransactionRs.fromEntity(transactionService.create(request))

    @GetMapping("/{id}")
    fun getById(@PathVariable id: UUID): TransactionRs =
        TransactionRs.fromEntity(transactionService.getById(id)) // todo check by userId

    @GetMapping("/user/{userId}")
    fun getUserTransactions(@PathVariable userId: String): List<TransactionRs> =
        transactionService.getUserTransactions(userId)
            .map { TransactionRs.fromEntity(it) }

    @PutMapping("/{id}")
    fun update(@PathVariable id: UUID, @RequestBody request: TransactionRq): TransactionRs =
        TransactionRs.fromEntity(transactionService.update(id, request))

    @DeleteMapping("/{id}")
    fun delete(@PathVariable id: UUID) = transactionService.delete(id) // todo check by userId

    @DeleteMapping("/user/{userId}/{displayId}")
    fun deleteByDisplayId(@PathVariable userId: Long, @PathVariable displayId: Long) =
        transactionService.delete(userId = userId, displayId = displayId)

    @PostMapping("/search")
    fun getTransactionsWithFilters(@RequestBody rq: TransactionSearchRq): List<TransactionRs> =
        transactionService.findTransactionsWithFilters(rq)

    @PostMapping("/search/page")
    fun getTransactionPage(
        @RequestBody filters: TransactionSearchRq,
        @PageableDefault(size = 7) pageable: Pageable
    ): TransactionSearchPage = transactionService.findTransactionPage(filters, pageable)

    @GetMapping("/exist/user/{userId}/{displayId}")
    fun isTransactionExist(@PathVariable userId: Long, @PathVariable displayId: Long): Boolean =
        transactionService.isExist(userId, displayId)
}