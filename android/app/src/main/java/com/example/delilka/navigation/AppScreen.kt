package com.example.delilka.navigation

import com.github.terrakok.cicerone.Screen

sealed interface AppScreen : Screen {
    data object Registration : AppScreen
    data object Login : AppScreen
    data object Groups : AppScreen
    data object CreateGroup : AppScreen
    data class GroupSnapshot(val groupId: String) : AppScreen
    data class AddExpense(val groupId: String) : AppScreen

    data class MemberProfile(
        val groupId: String,
        val memberId: String
    ) : AppScreen
    data object Profile : AppScreen
}