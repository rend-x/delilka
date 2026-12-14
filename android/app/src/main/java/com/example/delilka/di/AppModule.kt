package com.example.delilka.di

import com.example.delilka.data.GroupsRepository
import com.example.delilka.data.remote.BackendGroupsRepository
import com.example.delilka.data.remote.DelilkaApiClient
import com.example.delilka.data.remote.SessionStore
import com.example.delilka.ui.groups.CreateGroupViewModel
import com.github.terrakok.cicerone.Cicerone
import com.github.terrakok.cicerone.Router
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { Cicerone.create() }
    single { get<Cicerone<Router>>().router }
    single { get<Cicerone<Router>>().getNavigatorHolder() }

    single { SessionStore(androidContext()) }
    single { DelilkaApiClient(sessionStore = get()) }
    single { BackendGroupsRepository(apiClient = get(), sessionStore = get()) }
    single<GroupsRepository> { get<BackendGroupsRepository>() }

    viewModel { CreateGroupViewModel(groupsRepository = get(), router = get()) }
}