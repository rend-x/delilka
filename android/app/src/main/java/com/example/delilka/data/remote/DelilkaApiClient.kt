package com.example.delilka.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class ApiHttpException(
    val statusCode: Int,
    val body: String
) : RuntimeException("HTTP $statusCode: $body")

class DelilkaApiClient(
    private val baseUrl: String = "http://127.0.0.1:8000/api/v1",
    private val sessionStore: SessionStore
) {

    suspend fun login(phone: String, password: String): AuthSessionDto =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("phone", phone)
                .put("password", password)
            val response = request(
                method = "POST",
                path = "/auth/login",
                body = payload.toString(),
                requiresAuth = false
            )
            parseAuthSession(JSONObject(response.body))
        }

    suspend fun register(name: String, phone: String, password: String): AuthSessionDto =
        withContext(Dispatchers.IO) {
            val payload = JSONObject()
                .put("name", name)
                .put("phone", phone)
                .put("password", password)
            val response = request(
                method = "POST",
                path = "/auth/register",
                body = payload.toString(),
                requiresAuth = false,
                idempotencyKey = UUID.randomUUID().toString()
            )
            parseAuthSession(JSONObject(response.body))
        }

    suspend fun refreshSession(): AuthSessionDto? = withContext(Dispatchers.IO) {
        val current = sessionStore.getSession() ?: return@withContext null
        val payload = JSONObject().put("refresh_token", current.refreshToken)
        return@withContext try {
            val response = request(
                method = "POST",
                path = "/auth/refresh",
                body = payload.toString(),
                requiresAuth = false,
                allowRetryAuth = false
            )
            val updated = parseAuthSession(JSONObject(response.body))
            sessionStore.saveSession(updated)
            updated
        } catch (e: ApiHttpException) {
            if (e.statusCode == 401 || e.statusCode == 403) {
                sessionStore.clearSession()
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        sessionStore.getSession() ?: return@withContext
        try {
            request(
                method = "POST",
                path = "/auth/logout",
                body = null,
                requiresAuth = true,
                allowRetryAuth = false,
                idempotencyKey = UUID.randomUUID().toString()
            )
        } catch (e: ApiHttpException) {
            if (e.statusCode != 401) {
                // 204/401 — выход завершён; остальные коды (429/5xx) не блокируют локальный логаут
            }
        } catch (_: Exception) {
            // Без сети очищаем только локальные данные
        }
    }

    suspend fun getGroups(archived: Boolean? = false): List<GroupDto> = withContext(Dispatchers.IO) {
        val query = if (archived != null) "?archived=$archived" else ""
        val response = request(method = "GET", path = "/groups$query")
        val root = JSONObject(response.body)
        val items = root.optJSONArray("items") ?: JSONArray()
        (0 until items.length()).map { idx -> parseGroup(items.getJSONObject(idx)) }
    }

    suspend fun createGroup(name: String): GroupDto = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("name", name)
            .put("currency", "RUB")
        val response = request(
            method = "POST",
            path = "/groups",
            body = payload.toString(),
            idempotencyKey = UUID.randomUUID().toString()
        )
        parseGroup(JSONObject(response.body))
    }

    suspend fun getSnapshot(groupId: String): GroupSnapshotDto = withContext(Dispatchers.IO) {
        val response = request(method = "GET", path = "/groups/$groupId/snapshot")
        val json = JSONObject(response.body)
        val etagHeader = response.headers["ETag"]?.firstOrNull()
        val group = parseGroup(json.getJSONObject("group"))
        val resolvedEtag = etagHeader ?: "\"${group.revision}\""

        val membersArr = json.optJSONArray("members") ?: JSONArray()
        val members = (0 until membersArr.length()).map { i -> parseMember(membersArr.getJSONObject(i)) }

        val expensesArr = json.optJSONArray("expenses") ?: JSONArray()
        val expenses = (0 until expensesArr.length()).map { i -> parseExpense(expensesArr.getJSONObject(i)) }

        val repaymentsArr = json.optJSONArray("repayments") ?: JSONArray()
        val repayments = (0 until repaymentsArr.length()).map { i -> parseRepayment(repaymentsArr.getJSONObject(i)) }

        GroupSnapshotDto(
            group = group,
            etag = resolvedEtag,
            members = members,
            expenses = expenses,
            repayments = repayments
        )
    }

    suspend fun createExpense(
        groupId: String,
        ifMatchEtag: String,
        expense: ExpenseDataDto,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): ExpenseDto = withContext(Dispatchers.IO) {
        val payload = buildExpensePayload(expense)
        val response = request(
            method = "POST",
            path = "/groups/$groupId/expenses",
            body = payload.toString(),
            ifMatch = ensureQuotedEtag(ifMatchEtag),
            idempotencyKey = idempotencyKey
        )
        parseExpense(JSONObject(response.body))
    }

    suspend fun updateExpense(
        groupId: String,
        expenseId: String,
        ifMatchEtag: String,
        expense: ExpenseDataDto,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): ExpenseDto = withContext(Dispatchers.IO) {
        val payload = buildExpensePayload(expense)
        val response = request(
            method = "PUT",
            path = "/groups/$groupId/expenses/$expenseId",
            body = payload.toString(),
            ifMatch = ensureQuotedEtag(ifMatchEtag),
            idempotencyKey = idempotencyKey
        )
        parseExpense(JSONObject(response.body))
    }

    suspend fun deleteExpense(
        groupId: String,
        expenseId: String,
        ifMatchEtag: String,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): String? = withContext(Dispatchers.IO) {
        val response = request(
            method = "DELETE",
            path = "/groups/$groupId/expenses/$expenseId",
            ifMatch = ensureQuotedEtag(ifMatchEtag),
            idempotencyKey = idempotencyKey
        )
        response.headers["ETag"]?.firstOrNull()
    }

    suspend fun createInvitation(
        groupId: String,
        idempotencyKey: String = UUID.randomUUID().toString(),
        body: String? = null
    ): InvitationDto = withContext(Dispatchers.IO) {
        val response = request(
            method = "POST",
            path = "/groups/$groupId/invitations",
            body = body,
            idempotencyKey = idempotencyKey
        )
        val obj = JSONObject(response.body)
        InvitationDto(
            code = obj.getString("code"),
            url = obj.getString("url"),
            expiresAt = obj.getString("expires_at")
        )
    }

    suspend fun createLinkInvitation(
        groupId: String,
        memberId: String,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): InvitationDto = withContext(Dispatchers.IO) {
        val response = request(
            method = "POST",
            path = "/groups/$groupId/members/$memberId/link-invitations",
            body = "{}",
            idempotencyKey = idempotencyKey
        )
        val obj = JSONObject(response.body)
        InvitationDto(
            code = obj.getString("code"),
            url = obj.getString("url"),
            expiresAt = obj.getString("expires_at")
        )
    }

    suspend fun getInvitationPreview(invitationCode: String): InvitationPreviewDto =
        withContext(Dispatchers.IO) {
            val response = request(
                method = "GET",
                path = "/invitations/$invitationCode"
            )
            val obj = JSONObject(response.body)
            InvitationPreviewDto(
                groupId = obj.getString("group_id"),
                groupName = obj.getString("group_name"),
                kind = obj.getString("kind"),
                memberName = obj.optString("member_name").takeIf { it.isNotEmpty() && it != "null" },
                expiresAt = obj.getString("expires_at")
            )
        }

    suspend fun acceptInvitation(
        invitationCode: String,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): InvitationResultDto = withContext(Dispatchers.IO) {
        val response = request(
            method = "POST",
            path = "/invitations/$invitationCode/accept",
            body = "{}",
            idempotencyKey = idempotencyKey
        )
        val obj = JSONObject(response.body)
        InvitationResultDto(
            groupId = obj.getString("group_id"),
            status = obj.getString("status"),
            memberId = obj.optString("member_id").takeIf { it.isNotEmpty() && it != "null" },
            linkRequestId = obj.optString("link_request_id").takeIf { it.isNotEmpty() && it != "null" }
        )
    }

    suspend fun addMember(
        groupId: String,
        ifMatchEtag: String,
        name: String
    ): MemberDto = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("name", name.trim())
        val response = request(
            method = "POST",
            path = "/groups/$groupId/members",
            body = payload.toString(),
            ifMatch = ensureQuotedEtag(ifMatchEtag),
            idempotencyKey = UUID.randomUUID().toString()
        )
        parseMember(JSONObject(response.body))
    }

    suspend fun removeMember(
        groupId: String,
        memberId: String,
        ifMatchEtag: String,
        idempotencyKey: String = UUID.randomUUID().toString()
    ): String? = withContext(Dispatchers.IO) {
        val response = request(
            method = "DELETE",
            path = "/groups/$groupId/members/$memberId",
            ifMatch = ensureQuotedEtag(ifMatchEtag),
            idempotencyKey = idempotencyKey
        )
        response.headers["ETag"]?.firstOrNull()
    }

    private fun buildExpensePayload(expense: ExpenseDataDto): JSONObject {
        val contributionsJson = JSONArray().apply {
            expense.contributions.forEach { c ->
                put(JSONObject().put("member_id", c.memberId).put("amount_minor", c.amountMinor))
            }
        }
        val sharesJson = JSONArray().apply {
            expense.shares.forEach { s ->
                put(
                    JSONObject()
                        .put("member_id", s.memberId)
                        .put("amount_minor", s.amountMinor)
                        .apply { if (s.weight != null) put("weight", s.weight) }
                )
            }
        }
        return JSONObject()
            .put("title", expense.title)
            .put("amount_minor", expense.amountMinor)
            .put("currency", expense.currency)
            .put("contributions", contributionsJson)
            .put("split_mode", expense.splitMode)
            .put("shares", sharesJson)
            .apply {
                if (expense.category != null) {
                    put("category", expense.category)
                }
                if (expense.receiptFileIds.isNotEmpty()) {
                    put("receipt_file_ids", JSONArray(expense.receiptFileIds))
                }
            }
    }

    private fun ensureQuotedEtag(etag: String): String {
        val trimmed = etag.trim()
        return if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) trimmed else "\"$trimmed\""
    }

    private data class HttpResult(
        val code: Int,
        val body: String,
        val headers: Map<String, List<String>>
    )

    private suspend fun request(
        method: String,
        path: String,
        body: String? = null,
        requiresAuth: Boolean = true,
        ifMatch: String? = null,
        idempotencyKey: String? = null,
        allowRetryAuth: Boolean = true
    ): HttpResult {
        val token = if (requiresAuth) sessionStore.getSession()?.accessToken else null
        val result = executeRaw(method, path, body, token, ifMatch, idempotencyKey)

        if (result.code == 401 && requiresAuth && allowRetryAuth) {
            val refreshed = refreshSession()
            if (refreshed != null) {
                val retried = executeRaw(method, path, body, refreshed.accessToken, ifMatch, idempotencyKey)
                if (retried.code in 200..299) return retried
                throw ApiHttpException(retried.code, retried.body)
            } else {
                throw ApiHttpException(401, "Сессия истекла, войдите заново")
            }
        }

        if (result.code !in 200..299) {
            throw ApiHttpException(result.code, result.body)
        }
        return result
    }

    private fun executeRaw(
        method: String,
        path: String,
        body: String?,
        bearerToken: String?,
        ifMatch: String?,
        idempotencyKey: String?
    ): HttpResult {
        val url = URL("$baseUrl$path")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 15_000
            doInput = true
            setRequestProperty("Accept", "application/json")
            if (bearerToken != null) {
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            if (ifMatch != null) {
                setRequestProperty("If-Match", ifMatch)
            }
            if (idempotencyKey != null) {
                setRequestProperty("Idempotency-Key", idempotencyKey)
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body)
                    writer.flush()
                }
            }
        }

        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()
            val normalizedHeaders = conn.headerFields
                .filterKeys { it != null }
                .mapKeys { it.key.lowercase() }
            val headersWithEtag = normalizedHeaders.toMutableMap().apply {
                normalizedHeaders["etag"]?.let { put("ETag", it) }
            }
            HttpResult(code, text, headersWithEtag)
        } finally {
            conn.disconnect()
        }
    }

    private fun parseAuthSession(json: JSONObject): AuthSessionDto {
        val user = json.getJSONObject("user")
        return AuthSessionDto(
            userId = user.getString("id"),
            userName = user.getString("name"),
            initials = user.optString("initials", user.getString("name").take(1)),
            accessToken = json.getString("access_token"),
            refreshToken = json.getString("refresh_token")
        )
    }

    private fun parseGroup(json: JSONObject): GroupDto = GroupDto(
        id = json.getString("id"),
        name = json.getString("name"),
        currency = json.optString("currency", "RUB"),
        ownerMemberId = json.getString("owner_member_id"),
        archived = json.optBoolean("archived", false),
        revision = json.optLong("revision", 1L),
        createdAt = json.optString("created_at", "")
    )

    private fun parseMember(json: JSONObject): MemberDto = MemberDto(
        id = json.getString("id"),
        userId = json.optString("user_id").takeIf { it.isNotEmpty() && it != "null" },
        name = json.getString("name"),
        avatarFileId = json.optString("avatar_file_id").takeIf { it.isNotEmpty() && it != "null" },
        role = json.optString("role", "member"),
        state = json.optString("state", "active")
    )

    private fun parseExpense(json: JSONObject): ExpenseDto {
        val dataJson = json.getJSONObject("data")
        val contribArr = dataJson.optJSONArray("contributions") ?: JSONArray()
        val contributions = (0 until contribArr.length()).map { i ->
            val item = contribArr.getJSONObject(i)
            ContributionDto(
                memberId = item.getString("member_id"),
                amountMinor = item.getLong("amount_minor")
            )
        }
        val sharesArr = dataJson.optJSONArray("shares") ?: JSONArray()
        val shares = (0 until sharesArr.length()).map { i ->
            val item = sharesArr.getJSONObject(i)
            ShareDto(
                memberId = item.getString("member_id"),
                amountMinor = item.getLong("amount_minor"),
                weight = item.optString("weight").takeIf { it.isNotEmpty() && it != "null" }
            )
        }
        val receiptsArr = dataJson.optJSONArray("receipt_file_ids") ?: JSONArray()
        val receipts = (0 until receiptsArr.length()).map { i -> receiptsArr.getString(i) }

        return ExpenseDto(
            id = json.getString("id"),
            groupId = json.getString("group_id"),
            createdBy = json.optString("created_by", ""),
            deletedAt = json.optString("deleted_at").takeIf { it.isNotEmpty() && it != "null" },
            data = ExpenseDataDto(
                title = dataJson.getString("title"),
                amountMinor = dataJson.getLong("amount_minor"),
                currency = dataJson.optString("currency", "RUB"),
                contributions = contributions,
                splitMode = dataJson.optString("split_mode", "equal"),
                shares = shares,
                category = dataJson.optString("category").takeIf { it.isNotEmpty() && it != "null" },
                receiptFileIds = receipts
            )
        )
    }

    private fun parseRepayment(json: JSONObject): RepaymentDto = RepaymentDto(
        id = json.getString("id"),
        groupId = json.getString("group_id"),
        senderMemberId = json.getString("sender_member_id"),
        recipientMemberId = json.getString("recipient_member_id"),
        amountMinor = json.getLong("amount_minor"),
        status = json.optString("status", "pending")
    )
}