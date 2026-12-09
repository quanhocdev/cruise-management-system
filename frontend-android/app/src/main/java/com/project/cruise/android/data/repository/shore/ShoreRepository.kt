
package com.project.cruise.android.data.repository.shore

import android.content.Context
import com.google.gson.Gson
import com.project.cruise.android.data.auth.TokenManager
import com.project.cruise.android.data.dto.nfc.NfcResolveRequest
import com.project.cruise.android.data.dto.nfc.NfcResolveResponse
import com.project.cruise.android.data.dto.shore.ActivityVisitTourResponse
import com.project.cruise.android.data.dto.shore.ActivityVisitUsageRequest
import com.project.cruise.android.data.dto.shore.ActivityVisitUsageResponse
import com.project.cruise.android.data.local.CruiseDatabase
import com.project.cruise.android.data.local.pos.PosCommandEntity
import com.project.cruise.android.data.local.pos.PosCommandStatus
import com.project.cruise.android.data.network.core.RetrofitClient
import com.project.cruise.android.worker.PosCommandSyncWorker
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

sealed interface ActivityVisitUsageSubmissionResult {
    data class Confirmed(
        val response: ActivityVisitUsageResponse
    ) : ActivityVisitUsageSubmissionResult

    data object Queued : ActivityVisitUsageSubmissionResult
}

class ShoreRepository(context: Context) {

    private val appContext = context.applicationContext

    private val commandDao =
        CruiseDatabase.getInstance(appContext).posCommandDao()

    private val gson = Gson()

    private val apiService =
        RetrofitClient.createShoreApiService(
            TokenManager(appContext)
        )

    suspend fun resolveNfc(
        nfcCardUid: String
    ): NfcResolveResponse {
        return apiService.resolveShoreNfc(
            NfcResolveRequest(nfcCardUid = nfcCardUid)
        )
    }

    suspend fun getActivityVisitTours(
        tourId: String
    ): List<ActivityVisitTourResponse> {
        return apiService.getShoreActivityVisitTours(tourId)
    }

    suspend fun createActivityVisitUsage(
        nfcCardUid: String,
        visitTourId: String
    ): ActivityVisitUsageSubmissionResult {

        require(nfcCardUid.isNotBlank()) {
            "Mã NFC không hợp lệ."
        }

        require(visitTourId.isNotBlank()) {
            "Hoạt động tham quan không hợp lệ."
        }

        val requestId = UUID.randomUUID().toString()
        val localId = UUID.randomUUID().toString()

        val request = ActivityVisitUsageRequest(
            nfcCardUid = nfcCardUid,
            visitTourId = visitTourId,
            clientRequestId = requestId
        )

        val command = PosCommandEntity(
            localId = localId,
            clientRequestId = requestId,
            operation = "ACTIVITY_VISIT_USAGE",
            payloadJson = gson.toJson(request),
            status = PosCommandStatus.PENDING_SYNC.name
        )

        // Lưu giao dịch trước khi gửi lên backend.
        commandDao.insert(command)

        // Chỉ tiến trình claim thành công mới được gửi request.
        val claimed = commandDao.claimForSync(localId)

        if (claimed == 0) {
            throw IllegalStateException(
                "Không thể nhận lệnh sử dụng hoạt động tham quan để đồng bộ."
            )
        }

        return try {
            val response =
                apiService.createActivityVisitUsage(request)

            commandDao.markConfirmed(localId)

            ActivityVisitUsageSubmissionResult.Confirmed(response)

        } catch (error: CancellationException) {

            commandDao.markPending(
                localId = localId,
                error = "Yêu cầu bị gián đoạn, cần đồng bộ lại."
            )

            PosCommandSyncWorker.schedule(appContext)

            throw error

        } catch (error: HttpException) {

            val permanent = error.code() in setOf(
                400,
                403,
                404,
                422
            )

            val serverMessage = runCatching {
                error.response()
                    ?.errorBody()
                    ?.string()
                    ?.let { body ->
                        com.project.cruise.android.data.repository.pos
                            .PosCommandErrors.message(body)
                    }
            }.getOrNull()

            if (permanent) {
                val message = serverMessage
                    ?: "Máy chủ từ chối giao dịch tham quan. HTTP ${error.code()}"

                commandDao.markFailed(
                    localId = localId,
                    error = message
                )

                throw IllegalStateException(message, error)
            }

            commandDao.markPending(
                localId = localId,
                error = serverMessage
                    ?: "Chưa thể đồng bộ giao dịch tham quan. HTTP ${error.code()}"
            )

            PosCommandSyncWorker.schedule(appContext)

            ActivityVisitUsageSubmissionResult.Queued

        } catch (error: IOException) {

            commandDao.markPending(
                localId = localId,
                error = "Mất kết nối tới máy chủ. Giao dịch tham quan đã được lưu trên thiết bị."
            )

            PosCommandSyncWorker.schedule(appContext)

            ActivityVisitUsageSubmissionResult.Queued

        } catch (error: Exception) {

            commandDao.markFailed(
                localId = localId,
                error = error.message
                    ?: "Không thể xử lý giao dịch tham quan."
            )

            throw error
        }
    }
}
