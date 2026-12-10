
package com.project.cruise.android.data.repository.convenience

import android.content.Context
import com.google.gson.Gson
import com.project.cruise.android.data.auth.TokenManager
import com.project.cruise.android.data.dto.convenience.ProductTourResponse
import com.project.cruise.android.data.dto.convenience.ProductUsageRequest
import com.project.cruise.android.data.dto.convenience.ProductUsageResponse
import com.project.cruise.android.data.dto.convenience.ServiceTourResponse
import com.project.cruise.android.data.dto.convenience.ServiceUsageRequest
import com.project.cruise.android.data.dto.convenience.ServiceUsageResponse
import com.project.cruise.android.data.dto.nfc.NfcResolveRequest
import com.project.cruise.android.data.dto.nfc.NfcResolveResponse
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

sealed interface ProductUsageSubmissionResult {
    data class Confirmed(
        val response: ProductUsageResponse
    ) : ProductUsageSubmissionResult

    data object Queued : ProductUsageSubmissionResult
}

sealed interface ServiceUsageSubmissionResult {
    data class Confirmed(
        val response: ServiceUsageResponse
    ) : ServiceUsageSubmissionResult

    data object Queued : ServiceUsageSubmissionResult
}

class ConvenienceRepository(context: Context) {

    private val appContext = context.applicationContext

    private val commandDao =
        CruiseDatabase.getInstance(appContext).posCommandDao()

    private val gson = Gson()

    private val apiService =
        RetrofitClient.createConvenienceApiService(
            TokenManager(appContext)
        )

    suspend fun resolveNfc(
        nfcCardUid: String
    ): NfcResolveResponse {
        return apiService.resolveConvenienceNfc(
            NfcResolveRequest(nfcCardUid = nfcCardUid)
        )
    }

    suspend fun getProductTours(
        tourId: String
    ): List<ProductTourResponse> {
        return apiService.getConvenienceProductTours(tourId)
    }

    suspend fun getServiceTours(
        tourId: String
    ): List<ServiceTourResponse> {
        return apiService.getConvenienceServiceTours(tourId)
    }

    suspend fun createProductUsage(
        nfcCardUid: String,
        productTourId: String,
        quantity: Int
    ): ProductUsageSubmissionResult {

        require(nfcCardUid.isNotBlank()) {
            "Mã NFC không hợp lệ."
        }

        require(productTourId.isNotBlank()) {
            "Sản phẩm không hợp lệ."
        }

        require(quantity > 0) {
            "Số lượng phải lớn hơn 0."
        }

        val requestId = UUID.randomUUID().toString()
        val localId = UUID.randomUUID().toString()

        val request = ProductUsageRequest(
            nfcCardUid = nfcCardUid,
            productTourId = productTourId,
            quantity = quantity,
            clientRequestId = requestId
        )

        val command = PosCommandEntity(
            localId = localId,
            clientRequestId = requestId,
            operation = "PRODUCT_USAGE",
            payloadJson = gson.toJson(request),
            status = PosCommandStatus.PENDING_SYNC.name
        )

        commandDao.insert(command)

        val claimed = commandDao.claimForSync(localId)

        if (claimed == 0) {
            throw IllegalStateException(
                "Không thể nhận lệnh mua sản phẩm để đồng bộ."
            )
        }

        return try {
            val response = apiService.createProductUsage(request)

            commandDao.markConfirmed(localId)

            ProductUsageSubmissionResult.Confirmed(response)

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
                    ?: "Máy chủ từ chối giao dịch. HTTP ${error.code()}"

                commandDao.markFailed(
                    localId = localId,
                    error = message
                )

                throw IllegalStateException(message, error)
            }

            commandDao.markPending(
                localId = localId,
                error = serverMessage
                    ?: "Chưa thể đồng bộ giao dịch. HTTP ${error.code()}"
            )

            PosCommandSyncWorker.schedule(appContext)

            ProductUsageSubmissionResult.Queued

        } catch (error: IOException) {
            commandDao.markPending(
                localId = localId,
                error = "Mất kết nối tới máy chủ. Giao dịch đã được lưu trên thiết bị."
            )

            PosCommandSyncWorker.schedule(appContext)

            ProductUsageSubmissionResult.Queued

        } catch (error: Exception) {
            commandDao.markFailed(
                localId = localId,
                error = error.message ?: "Không thể xử lý giao dịch."
            )

            throw error
        }
    }

    suspend fun createServiceUsage(
        nfcCardUid: String,
        serviceTourId: String
    ): ServiceUsageSubmissionResult {

        require(nfcCardUid.isNotBlank()) {
            "Mã NFC không hợp lệ."
        }

        require(serviceTourId.isNotBlank()) {
            "Dịch vụ không hợp lệ."
        }

        val requestId = UUID.randomUUID().toString()
        val localId = UUID.randomUUID().toString()

        val request = ServiceUsageRequest(
            nfcCardUid = nfcCardUid,
            serviceTourId = serviceTourId,
            clientRequestId = requestId
        )

        val command = PosCommandEntity(
            localId = localId,
            clientRequestId = requestId,
            operation = "SERVICE_USAGE",
            payloadJson = gson.toJson(request),
            status = PosCommandStatus.PENDING_SYNC.name
        )

        // Lưu lệnh vào Room trước khi gọi backend.
        commandDao.insert(command)

        // Chỉ tiến trình nhận được claim mới được gửi request.
        val claimed = commandDao.claimForSync(localId)

        if (claimed == 0) {
            throw IllegalStateException(
                "Không thể nhận lệnh sử dụng dịch vụ để đồng bộ."
            )
        }

        return try {
            val response = apiService.createServiceUsage(request)

            commandDao.markConfirmed(localId)

            ServiceUsageSubmissionResult.Confirmed(response)

        } catch (error: CancellationException) {
            commandDao.markPending(
                localId = localId,
                error = "Yêu cầu sử dụng dịch vụ bị gián đoạn, cần đồng bộ lại."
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
                    ?: "Máy chủ từ chối giao dịch dịch vụ. HTTP ${error.code()}"

                commandDao.markFailed(
                    localId = localId,
                    error = message
                )

                throw IllegalStateException(message, error)
            }

            commandDao.markPending(
                localId = localId,
                error = serverMessage
                    ?: "Chưa thể đồng bộ giao dịch dịch vụ. HTTP ${error.code()}"
            )

            PosCommandSyncWorker.schedule(appContext)

            ServiceUsageSubmissionResult.Queued

        } catch (error: IOException) {
            commandDao.markPending(
                localId = localId,
                error = "Mất kết nối tới máy chủ. Giao dịch dịch vụ đã được lưu trên thiết bị."
            )

            PosCommandSyncWorker.schedule(appContext)

            ServiceUsageSubmissionResult.Queued

        } catch (error: Exception) {
            commandDao.markFailed(
                localId = localId,
                error = error.message
                    ?: "Không thể xử lý giao dịch dịch vụ."
            )

            throw error
        }
    }
}
