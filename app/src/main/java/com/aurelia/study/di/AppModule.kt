package com.aurelia.study.di

import androidx.room.Room
import com.aurelia.study.data.cache.StudyDatabase
import com.aurelia.study.data.repository.PdfAnnotationRepository
import com.aurelia.study.data.repository.ProfileRepository
import com.aurelia.study.data.repository.ResourceRepository
import com.aurelia.study.data.repository.StudyRepository
import com.aurelia.study.data.workspace.WorkspaceManager
import com.aurelia.study.theme.ThemePreferences
import com.aurelia.study.theme.ThemeViewModel
import com.aurelia.study.ui.deadlines.DeadlinesViewModel
import com.aurelia.study.ui.library.LibraryViewModel
import com.aurelia.study.ui.pdf.PdfViewModel
import com.aurelia.study.ui.profiles.ProfileViewModel
import com.aurelia.study.ui.today.TodayViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { ThemePreferences(get()) }
    single { WorkspaceManager(get()) }
    single { ProfileRepository(get(), get()) }
    single { ResourceRepository(get(), get(), get()) }
    single { PdfAnnotationRepository(get(), get()) }

    // Derived cache. It can be deleted and rebuilt from workspace sidecars.
    single {
        Room.databaseBuilder(
            get(),
            StudyDatabase::class.java,
            "aurelia-cache.db",
        )
            .fallbackToDestructiveMigration()
            .build()
    }
    single { get<StudyDatabase>().resourceDao() }
    single { get<StudyDatabase>().examDao() }
    single { get<StudyDatabase>().focusSessionDao() }
    single { get<StudyDatabase>().checkInDao() }
    single { StudyRepository(get(), get(), get(), get(), get()) }

    viewModel { ThemeViewModel(get()) }
    viewModel { ProfileViewModel(get()) }
    viewModel { LibraryViewModel(get(), get()) }
    viewModel { PdfViewModel(get(), get(), get(), get(), get()) }
    viewModel { TodayViewModel(get(), get()) }
    viewModel { DeadlinesViewModel(get(), get()) }
}
