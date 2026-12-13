package com.example.delilka.domain

data class User(
    val id: String,
    val name: String,
    val phone: String?,
    val phoneVerified: Boolean,
    val initials: String,
    val createdAt: String
)