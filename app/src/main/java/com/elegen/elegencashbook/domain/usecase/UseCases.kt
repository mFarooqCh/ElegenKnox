package com.elegen.elegencashbook.domain.usecase

import com.elegen.elegencashbook.core.money.Money
import com.elegen.elegencashbook.core.money.sum
import com.elegen.elegencashbook.core.permission.Permission
import com.elegen.elegencashbook.domain.model.BalanceSummary
import com.elegen.elegencashbook.domain.model.Book
import com.elegen.elegencashbook.domain.model.BookWithBalance
import com.elegen.elegencashbook.domain.model.Business
import com.elegen.elegencashbook.domain.model.BusinessOverview
import com.elegen.elegencashbook.domain.model.EntryType
import com.elegen.elegencashbook.domain.model.HistoryEntityType
import com.elegen.elegencashbook.domain.model.HistoryEntry
import com.elegen.elegencashbook.domain.model.Transaction
import com.elegen.elegencashbook.domain.repository.BookRepository
import com.elegen.elegencashbook.domain.repository.BusinessRepository
import com.elegen.elegencashbook.domain.repository.HistoryRepository
import com.elegen.elegencashbook.domain.repository.PermissionRepository
import com.elegen.elegencashbook.domain.repository.SettingsRepository
import com.elegen.elegencashbook.domain.repository.SyncScheduler
import com.elegen.elegencashbook.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** Use cases (spec §12): one job each. Constructor-injected repository interfaces only. */

private const val MAX_NAME_LENGTH = 64
private const val MAX_DESCRIPTION_LENGTH = 512

class CreateBusiness @Inject constructor(private val repo: BusinessRepository) {
    suspend operator fun invoke(name: String): Business {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Business name required" }
        require(trimmed.length <= MAX_NAME_LENGTH) { "Business name too long" }
        return repo.create(trimmed)
    }
}

class RenameBusiness @Inject constructor(private val repo: BusinessRepository) {
    suspend operator fun invoke(businessId: String, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Business name required" }
        require(trimmed.length <= MAX_NAME_LENGTH) { "Business name too long" }
        repo.rename(businessId, trimmed)
    }
}

class DeleteBusiness @Inject constructor(private val repo: BusinessRepository) {
    suspend operator fun invoke(businessId: String) = repo.softDelete(businessId)
}

class ListMyBusinesses @Inject constructor(private val repo: BusinessRepository) {
    operator fun invoke(): Flow<List<BusinessOverview>> = repo.observeBusinesses()
}

class SwitchBusiness @Inject constructor(private val settings: SettingsRepository) {
    suspend operator fun invoke(businessId: String) = settings.setActiveBusinessId(businessId)
}

class ObserveActiveBusinessId @Inject constructor(private val settings: SettingsRepository) {
    operator fun invoke(): Flow<String?> = settings.activeBusinessId
}

/** Pull-to-refresh (spec §6.4 latency fix): forces an immediate delta pull instead of waiting on
 * Realtime or the 15-min periodic worker. */
class RefreshNow @Inject constructor(private val scheduler: SyncScheduler) {
    operator fun invoke() = scheduler.requestPull()
}

class ObservePullActive @Inject constructor(private val scheduler: SyncScheduler) {
    operator fun invoke(): Flow<Boolean> = scheduler.observePullActive()
}

class CreateBook @Inject constructor(private val repo: BookRepository) {
    suspend operator fun invoke(businessId: String, name: String): Book {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Book name required" }
        require(trimmed.length <= MAX_NAME_LENGTH) { "Book name too long" }
        return repo.create(businessId, trimmed)
    }
}

class ListBooks @Inject constructor(private val repo: BookRepository) {
    operator fun invoke(businessId: String): Flow<List<BookWithBalance>> =
        repo.observeBooksWithBalance(businessId)
}

class RenameBook @Inject constructor(private val repo: BookRepository) {
    suspend operator fun invoke(bookId: String, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Book name required" }
        require(trimmed.length <= MAX_NAME_LENGTH) { "Book name too long" }
        repo.rename(bookId, trimmed)
    }
}

class DeleteBook @Inject constructor(private val repo: BookRepository) {
    suspend operator fun invoke(bookId: String) = repo.softDelete(bookId)
}

class RestoreBook @Inject constructor(private val repo: BookRepository) {
    suspend operator fun invoke(bookId: String) = repo.restore(bookId)
}

class DuplicateBook @Inject constructor(private val repo: BookRepository) {
    suspend operator fun invoke(bookId: String): Book = repo.duplicate(bookId)
}

class MoveBook @Inject constructor(private val repo: BookRepository) {
    suspend operator fun invoke(bookId: String, targetBusinessId: String) = repo.move(bookId, targetBusinessId)
}

class ObserveBookEntries @Inject constructor(private val repo: TransactionRepository) {
    operator fun invoke(bookId: String): Flow<List<Transaction>> = repo.observeEntries(bookId)
}

class AddTransaction @Inject constructor(private val repo: TransactionRepository) {
    suspend operator fun invoke(
        bookId: String,
        type: EntryType,
        amount: Money,
        description: String,
        createdAt: Long,
    ): Transaction {
        require(amount.isPositive) { "Amount must be greater than 0" }
        val trimmed = description.trim()
        require(trimmed.length <= MAX_DESCRIPTION_LENGTH) { "Description too long" }
        return repo.add(bookId, type, amount, trimmed, createdAt)
    }
}

class UpdateTransaction @Inject constructor(private val repo: TransactionRepository) {
    suspend operator fun invoke(transaction: Transaction) {
        require(transaction.amount.isPositive) { "Amount must be greater than 0" }
        require(transaction.description.length <= MAX_DESCRIPTION_LENGTH) { "Description too long" }
        repo.update(transaction)
    }
}

class DeleteTransaction @Inject constructor(private val repo: TransactionRepository) {
    suspend operator fun invoke(id: String) = repo.softDelete(id)
}

class RestoreTransaction @Inject constructor(private val repo: TransactionRepository) {
    suspend operator fun invoke(id: String) = repo.restore(id)
}

class ObserveTransaction @Inject constructor(private val repo: TransactionRepository) {
    operator fun invoke(id: String): Flow<Transaction?> = repo.observeById(id)
}

class MoveTransaction @Inject constructor(private val repo: TransactionRepository) {
    suspend operator fun invoke(id: String, targetBookId: String) = repo.move(id, targetBookId)
}

class CopyTransaction @Inject constructor(private val repo: TransactionRepository) {
    suspend operator fun invoke(id: String, targetBookId: String): Transaction = repo.copyTo(id, targetBookId)
}

class GetEntityHistory @Inject constructor(private val repo: HistoryRepository) {
    operator fun invoke(entityType: HistoryEntityType, entityId: String): Flow<List<HistoryEntry>> =
        repo.observeForEntity(entityType, entityId)
}

/** UX-gating only (spec §8.3) — never the security boundary; RLS + Postgres triggers enforce writes. */
class GetEffectivePermissions @Inject constructor(private val repo: PermissionRepository) {
    operator fun invoke(bookId: String): Flow<Set<Permission>> = repo.observeEffectivePermissions(bookId)
}

/** Display only (e.g. the business switcher's role badge) — see [PermissionRepository.myBusinessRole]. */
class GetMyBusinessRole @Inject constructor(private val repo: PermissionRepository) {
    suspend operator fun invoke(businessId: String) = repo.myBusinessRole(businessId)
}

/** Books a member is explicitly ALLOW-granted (from the local mirror) — pre-checks the edit-member sheet. */
class GetMemberGrantedBooks @Inject constructor(private val repo: PermissionRepository) {
    suspend operator fun invoke(userUid: String, bookIds: List<String>): Set<String> = repo.grantedBookIds(userUid, bookIds)
}


/** Balance math — exact Money arithmetic; overflow throws (constitution §4). */
class GetBalance @Inject constructor() {
    operator fun invoke(entries: List<Transaction>): BalanceSummary {
        val totalIn = entries.filter { it.type == EntryType.CASH_IN }.map { it.amount }.sum()
        val totalOut = entries.filter { it.type == EntryType.CASH_OUT }.map { it.amount }.sum()
        return BalanceSummary(totalIn, totalOut)
    }
}

/** Daily Reminder skip check: any Entry of mine dated [today] (local day in [zone]), in any Book or Business. */
class HasOwnEntryOnDay @Inject constructor(private val repo: TransactionRepository) {
    suspend operator fun invoke(today: LocalDate, zone: ZoneId): Boolean {
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return repo.hasOwnEntryBetween(start, end)
    }
}
