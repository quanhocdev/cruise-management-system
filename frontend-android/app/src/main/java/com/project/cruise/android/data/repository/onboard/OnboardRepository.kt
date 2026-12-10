
package com.project.cruise.android.data.repository.onboard

import android.content.Context
import com.google.gson.Gson
import com.project.cruise.android.data.auth.TokenManager
import com.project.cruise.android.data.dto.nfc.NfcResolveRequest
import com.project.cruise.android.data.dto.nfc.NfcResolveResponse
import com.project.cruise.android.data.dto.onboard.ActivityCruiseTourResponse
import com.project.cruise.android.data.dto.onboard.ActivityCruiseUsageRequest
import com.project.cruise.android.data.dto.onboard.ActivityCruiseUsageResponse
import com.project.cruise.android.data.local.CruiseDatabase
import com.project.cruise.android.data.local.pos.PosCommandEntity
import com.project.cruise.android.data.local.pos.PosCommandStatus
import com.project.cruise.android.data.network.core.RetrofitClient
import com.project.cruise.android.data.repository.pos.PosCommandErrors
import com.project.cruise.android.worker.PosCommandSyncWorker
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import java.util.UUID

sealed interface ActivityCruiseUsageSubmissionResult {
    data class Confirmed(
        val response: ActivityCruiseUsageResponse
    ) : ActivityCruiseUsageSubmissionResult

    data object Queued : ActivityCruiseUsageSubmissionResult
}

class OnboardRepository(context: Context) {

    private val appContext = context.applicationContext

    private val commandDao =
        CruiseDatabase.getInstance(appContext).posCommandDao()

    private val gson = Gson()

    private val apiService =
        RetrofitClient.createOnboardApiService(
            TokenManager(appContext)
        )

    suspend fun resolveNfc(
        nfcCardUid: String
    ): NfcResolveResponse {
        return apiService.resolveOnboardNfc(
            NfcResolveRequest(
                nfcCardUid = nfcCardUid
            )
        )
    }

    suspend fun getActivityCruiseTours(
        tourId: String
    ): List<ActivityCruiseTourResponse> {
        return apiService.getOnboardActivityCruiseTours(tourId)
    }

    suspend fun createActivityCruiseUsage(
        nfcCardUid: String,
        activityCruiseTourId: String
    ): ActivityCruiseUsageSubmissionResult {

        require(nfcCardUid.isNotBlank()) {
            "Mã NFC không hợp lệ."
        }

        require(activityCruiseTourId.isNotBlank()) {
            "Hoạt động trên tàu không hợp lệ."
        }

        val requestId = UUID.randomUUID().toString()
        val localId = UUID.randomUUID().toString()

        val request = ActivityCruiseUsageRequest(
            nfcCardUid = nfcCardUid,
            activityCruiseTourId = activityCruiseTourId,
            clientRequestId = requestId
        )

        val command = PosCommandEntity(
            localId = localId,
            clientRequestId = requestId,
            operation = "ACTIVITY_CRUISE_USAGE",
            payloadJson = gson.toJson(request),
            status = PosCommandStatus.PENDING_SYNC.name
        )

        // Lưu lệnh vào Room trước khi gọi backend.
        commandDao.insert(command)

        // Chỉ tiến trình claim thành công mới được gửi request.
        val claimed = commandDao.claimForSync(localId)

        if (claimed == 0) {
            throw IllegalStateException(
                "Không thể nhận lệnh sử dụng hoạt động trên tàu để đồng bộ."
            )
        }

        return try {
            val response =
                apiService.createActivityCruiseUsage(request)

            commandDao.markConfirmed(localId)

            ActivityCruiseUsageSubmissionResult.Confirmed(response)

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
                    ?.let { PosCommandErrors.message(it) }
            }.getOrNull()

            if (permanent) {
                val message = serverMessage
                    ?: "Máy chủ từ chối giao dịch hoạt động trên tàu. HTTP ${error.code()}"

                commandDao.markFailed(
                    localId = localId,
                    error = message
                )

                throw IllegalStateException(message, error)
            }

            commandDao.markPending(
                localId = localId,
                error = serverMessage
                    ?: "Chưa thể đồng bộ giao dịch hoạt động trên tàu. HTTP ${error.code()}"
            )

            PosCommandSyncWorker.schedule(appContext)

            ActivityCruiseUsageSubmissionResult.Queued

        } catch (error: IOException) {

            commandDao.markPending(
                localId = localId,
                error = "Mất kết nối tới máy chủ. Giao dịch hoạt động trên tàu đã được lưu trên thiết bị."
            )

            PosCommandSyncWorker.schedule(appContext)

            ActivityCruiseUsageSubmissionResult.Queued

        } catch (error: Exception) {

            commandDao.markFailed(
                localId = localId,
                error = error.message
                    ?: "Không thể xử lý giao dịch hoạt động trên tàu."
            )

            throw error
        }
    }
}
