package com.aurelia.study.di

import androidx.room.Room
import com.aurelia.study.data.cache.StudyDatabase
import com.aurelia.study.data.workspace.WorkspaceManager
import com.aurelia.study.theme.ThemePreferences
import com.aurelia.study.theme.ThemeViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { ThemePreferences(get()) }
    single { WorkspaceManager(get()) }

    // Derived cache. It can be deleted and rebuilt from workspace sidecars.
    single {
        Room.databaseBuilder(
            get(),
            StudyDatabase::class.java,
            "aurelia-cache.db",
        ).build()
    }
    single { get<StudyDatabase>().resourceDao() }

    viewModel { ThemeViewModel(get()) }
}
