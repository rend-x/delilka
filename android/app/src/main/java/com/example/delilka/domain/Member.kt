package com.example.delilka.domain

enum class MemberRole {
    OWNER,
    MEMBER
}

enum class MemberState {
    ACTIVE,
    LEFT,
    REMOVED,
    ANONYMIZED
}

data class Member(
    val id: String,
    val userId: String?,
    val name: String,
    val role: MemberRole,
    val state: MemberState,
    val joinedAt: String
)