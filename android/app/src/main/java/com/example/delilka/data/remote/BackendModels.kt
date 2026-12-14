package com.example.delilka.data.remote

data class AuthSessionDto(
    val userId: String,
    val userName: String,
    val initials: String,
    val accessToken: String,
    val refreshToken: String
)

data class GroupDto(
    val id: String,
    val name: String,
    val currency: String,
    val ownerMemberId: String,
    val archived: Boolean,
    val revision: Long,
    val createdAt: String
)

data class MemberDto(
    val id: String,
    val userId: String?,
    val name: String,
    val avatarFileId: String?,
    val role: String,
    val state: String
)

data class ContributionDto(
    val memberId: String,
    val amountMinor: Long
)

data class ShareDto(
    val memberId: String,
    val amountMinor: Long,
    val weight: String? = null
)

data class ExpenseDataDto(
    val title: String,
    val amountMinor: Long,
    val currency: String = "RUB",
    val contributions: List<ContributionDto>,
    val splitMode: String,
    val shares: List<ShareDto>,
    val category: String? = null,
    val receiptFileIds: List<String> = emptyList()
)

data class ExpenseDto(
    val id: String,
    val groupId: String,
    val createdBy: String,
    val deletedAt: String?,
    val data: ExpenseDataDto
)

data class RepaymentDto(
    val id: String,
    val groupId: String,
    val senderMemberId: String,
    val recipientMemberId: String,
    val amountMinor: Long,
    val status: String // "pending" | "confirmed" | "rejected"
)

data class GroupSnapshotDto(
    val group: GroupDto,
    val etag: String,
    val members: List<MemberDto>,
    val expenses: List<ExpenseDto>,
    val repayments: List<RepaymentDto>
)

data class InvitationDto(
    val code: String,
    val url: String,
    val expiresAt: String
)