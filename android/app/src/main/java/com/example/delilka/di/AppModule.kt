package com.example.delilka.di

import com.example.delilka.data.GroupsRepository
import com.example.delilka.data.InMemoryGroupsRepository
import com.example.delilka.ui.groups.CreateGroupViewModel
import com.github.terrakok.cicerone.Cicerone
import com.github.terrakok.cicerone.Router
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { Cicerone.create() }
    single { get<Cicerone<Router>>().router }
    single { get<Cicerone<Router>>().getNavigatorHolder() }

    single<GroupsRepository> { InMemoryGroupsRepository() }
    viewModel { CreateGroupViewModel(groupsRepository = get(), router = get()) }
}