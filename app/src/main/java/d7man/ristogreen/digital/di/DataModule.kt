package d7man.ristogreen.digital.di

import android.content.Context
import androidx.room.Room
import d7man.ristogreen.digital.data.ZorbixNetworkMonitor
import d7man.ristogreen.digital.data.database.DIRILAppDatabase
import d7man.ristogreen.digital.data.repository.GameRecordRepository
import d7man.ristogreen.digital.data.repository.PuzzleRepository
import d7man.ristogreen.digital.data.repository.ZorbixIntegrationRepository
import org.koin.android.ext.koin.androidApplication
import org.koin.dsl.module

private const val DB_NAME = "diril_puzzle_db"

val dataModule = module {
    single {
        Room.databaseBuilder(
            context = get(),
            klass = DIRILAppDatabase::class.java,
            name = DB_NAME
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    single { get<DIRILAppDatabase>().gameRecordDao() }

    single {
        GameRecordRepository(
            gameRecordDao = get(),
            ioDispatcher = get(DispatchersQualifiers.IO)
        )
    }

    single { PuzzleRepository() }

    single { ZorbixNetworkMonitor(androidApplication()) }

    single {
        ZorbixIntegrationRepository(
            context = androidApplication(),
            prefs = androidApplication().getSharedPreferences("diril_integration", Context.MODE_PRIVATE),
            networkMonitor = get(),
        )
    }

}