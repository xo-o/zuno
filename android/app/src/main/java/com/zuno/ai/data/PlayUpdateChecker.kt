package com.zuno.ai.data

import android.app.Activity
import android.content.Context
import android.os.Build
import com.google.android.play.core.appupdate.AppUpdateInfo as PlayAppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.tasks.await

data class PlayStoreUpdateStatus(
    val updateAvailable: Boolean,
    val availableVersionCode: Int?,
    val playReachable: Boolean,
    val playInfo: PlayAppUpdateInfo? = null,
)

object PlayUpdateChecker {
    private const val PLAY_STORE_PACKAGE = "com.android.vending"
    private const val REQUEST_CODE_APP_UPDATE = 4107

    fun isInstalledFromPlayStore(context: Context): Boolean = try {
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
        installer == PLAY_STORE_PACKAGE
    } catch (_: Exception) {
        false
    }

    suspend fun queryPlayStore(context: Context): PlayStoreUpdateStatus = try {
        val manager = AppUpdateManagerFactory.create(context)
        val info = manager.appUpdateInfo.await()
        val availability = info.updateAvailability()
        val isAvailable = availability == UpdateAvailability.UPDATE_AVAILABLE ||
            availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
        PlayStoreUpdateStatus(
            updateAvailable = isAvailable,
            availableVersionCode = info.availableVersionCode().takeIf { it > 0 },
            playReachable = true,
            playInfo = info,
        )
    } catch (_: Exception) {
        PlayStoreUpdateStatus(
            updateAvailable = false,
            availableVersionCode = null,
            playReachable = false,
            playInfo = null,
        )
    }

    /**
     * Attempts to launch Google Play's native In-App Update flow.
     * Returns true if the flow was started; false if the caller should fall back to opening Play Store.
     */
    fun startInAppUpdate(
        activity: Activity,
        playInfo: PlayAppUpdateInfo?,
        required: Boolean,
    ): Boolean {
        if (playInfo == null) return false
        val preferredType = if (required) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
        val chosenType = when {
            playInfo.isUpdateTypeAllowed(preferredType) -> preferredType
            playInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            playInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            else -> return false
        }
        return try {
            val manager = AppUpdateManagerFactory.create(activity)
            manager.startUpdateFlowForResult(
                playInfo,
                activity,
                AppUpdateOptions.newBuilder(chosenType).build(),
                REQUEST_CODE_APP_UPDATE,
            )
            true
        } catch (_: Exception) {
            false
        }
    }
}
