package ru.wimme.logic.model.entity

import jakarta.persistence.*
import ru.wimme.logic.model.transaction.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.util.*

@Entity
@Table(name = "transactions")
data class TransactionEntity(
    @Id // todo сделать составной ПК user_id+display_id?
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "display_id", nullable = false)
    val displayId : Long,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var type: TransactionType,
    @Column(name = "user_id", nullable = false)
    val userId: String,
    @Column(nullable = false)
    var category: String,
    @Column(nullable = false)
    var amount: BigDecimal,
    @Column(nullable = true)
    var comment: String?,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
) : BaseEntity()
