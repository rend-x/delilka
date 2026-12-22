package com.example.delilka.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

data class InvitationPreviewDto(
    val groupId: String,
    val groupName: String,
    val kind: String,
    val memberName: String?,
    val expiresAt: String
)

data class InvitationResultDto(
    val groupId: String,
    val status: String,
    val memberId: String?,
    val linkRequestId: String?
)

class InvitationRemoteDataSource(
    private val apiClient: DelilkaApiClient
) {
    suspend fun createInvitation(
        groupId: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
        body: String? = null
    ): InvitationDto = withContext(Dispatchers.IO) {
        apiClient.createInvitation(
            groupId = groupId,
            idempotencyKey = idempotencyKey,
            body = body
        )
    }

    suspend fun parseInvitation(rawJson: String): InvitationDto = withContext(Dispatchers.IO) {
        val obj = JSONObject(rawJson)
        InvitationDto(
            code = obj.getString("code"),
            url = obj.getString("url"),
            expiresAt = obj.getString("expires_at")
        )
    }

    suspend fun parseInvitationPreview(rawJson: String): InvitationPreviewDto = withContext(Dispatchers.IO) {
        val obj = JSONObject(rawJson)
        InvitationPreviewDto(
            groupId = obj.getString("group_id"),
            groupName = obj.getString("group_name"),
            kind = obj.getString("kind"),
            memberName = obj.optString("member_name").takeIf { it.isNotEmpty() && it != "null" },
            expiresAt = obj.getString("expires_at")
        )
    }

    suspend fun parseInvitationResult(rawJson: String): InvitationResultDto = withContext(Dispatchers.IO) {
        val obj = JSONObject(rawJson)
        InvitationResultDto(
            groupId = obj.getString("group_id"),
            status = obj.getString("status"),
            memberId = obj.optString("member_id").takeIf { it.isNotEmpty() && it != "null" },
            linkRequestId = obj.optString("link_request_id").takeIf { it.isNotEmpty() && it != "null" }
        )
    }
}