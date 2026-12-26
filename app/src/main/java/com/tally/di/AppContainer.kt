package com.tally.di

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.tally.data.backup.BackupManager
import com.tally.data.db.AppDatabase
import com.tally.data.db.SeedData
import com.tally.data.repo.LedgerRepository
import com.tally.ui.accounts.AccountDetailViewModel
import com.tally.ui.accounts.AccountEditViewModel
import com.tally.ui.accounts.AccountsViewModel
import com.tally.ui.categories.CategoriesViewModel
import com.tally.ui.detail.DetailViewModel
import com.tally.ui.home.HomeViewModel
import com.tally.ui.importing.BillImportViewModel
import com.tally.ui.importing.ImportMappingsViewModel
import com.tally.ui.importing.RepositoryBillImportGateway
import com.tally.ui.record.RecordViewModel
import com.tally.ui.settings.RecycleBinViewModel
import com.tally.ui.settings.SettingsViewModel
import com.tally.ui.stats.StatsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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
        repository.refreshTodaySnapshot()
    }

    val viewModelFactory: ViewModelProvider.Factory get() = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(repository) as T
            modelClass.isAssignableFrom(DetailViewModel::class.java) -> DetailViewModel(repository) as T
            modelClass.isAssignableFrom(AccountsViewModel::class.java) -> AccountsViewModel(repository) as T
            modelClass.isAssignableFrom(AccountDetailViewModel::class.java) -> AccountDetailViewModel(repository) as T
            modelClass.isAssignableFrom(AccountEditViewModel::class.java) -> AccountEditViewModel(repository) as T
            modelClass.isAssignableFrom(CategoriesViewModel::class.java) -> CategoriesViewModel(repository) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(backup, repository) as T
            modelClass.isAssignableFrom(RecycleBinViewModel::class.java) -> RecycleBinViewModel(repository) as T
            modelClass.isAssignableFrom(ImportMappingsViewModel::class.java) -> ImportMappingsViewModel(repository) as T
            modelClass.isAssignableFrom(BillImportViewModel::class.java) ->
                BillImportViewModel(RepositoryBillImportGateway(repository)) as T
            modelClass.isAssignableFrom(RecordViewModel::class.java) -> RecordViewModel(repository) as T
            modelClass.isAssignableFrom(StatsViewModel::class.java) -> StatsViewModel(repository) as T
            else -> error("未知的 ViewModel: $modelClass")
        }
    }
}
