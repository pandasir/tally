package com.tally.di

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tally.data.backup.BackupManager
import com.tally.data.db.AppDatabase
import com.tally.data.db.SeedData
import com.tally.data.repo.LedgerRepository
import com.tally.domain.balancesOf
import com.tally.domain.netWorthOf
import com.tally.ui.accounts.AccountEditViewModel
import com.tally.ui.accounts.AccountsViewModel
import com.tally.ui.detail.DetailViewModel
import com.tally.ui.home.HomeViewModel
import com.tally.ui.record.RecordViewModel
import com.tally.ui.settings.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppContainer(private val app: Application) {

    val database: AppDatabase by lazy { AppDatabase.build(app) }
    val repository: LedgerRepository by lazy { LedgerRepository(database) }
    val backup: BackupManager by lazy { BackupManager(app, repository) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            repository.ensureSeeded(SeedData.accounts)
            runCatching { backup.autoBackupIfDue() }
            runCatching { snapshotToday() }
        }
    }

    /** 每日净值快照，供以后画曲线用。 */
    suspend fun snapshotToday() {
        val snapshot = repository.loadAll()
        val liveIds = snapshot.transactions.filter { it.deletedAt == null }.mapTo(HashSet()) { it.id }
        val balances = balancesOf(snapshot.postings.filter { it.txnId in liveIds })
        val netWorth = netWorthOf(snapshot.accounts, balances)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        repository.saveSnapshot(today, netWorth)
    }

    val viewModelFactory: ViewModelProvider.Factory get() = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(repository) as T
            modelClass.isAssignableFrom(DetailViewModel::class.java) -> DetailViewModel(repository) as T
            modelClass.isAssignableFrom(AccountsViewModel::class.java) -> AccountsViewModel(repository) as T
            modelClass.isAssignableFrom(AccountEditViewModel::class.java) -> AccountEditViewModel(repository) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(backup) as T
            modelClass.isAssignableFrom(RecordViewModel::class.java) -> RecordViewModel(repository) as T
            else -> error("未知的 ViewModel: $modelClass")
        }
    }
}
