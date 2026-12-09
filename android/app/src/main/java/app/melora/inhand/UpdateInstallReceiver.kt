package app.melora.inhand

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirmation = if (android.os.Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirmation?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)?.let { context.startActivity(it) }
                    ?: saveResult(context, "Android didn’t open the installer. Open the downloaded APK from Downloads to continue.")
            }
            PackageInstaller.STATUS_SUCCESS -> saveResult(context, "Update installed successfully.")
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> saveResult(
                context,
                "Android rejected this APK’s signing key. Uninstall the old app, then install this release APK.",
            )
            PackageInstaller.STATUS_FAILURE_ABORTED -> saveResult(context, "The update was cancelled.")
            PackageInstaller.STATUS_FAILURE_STORAGE -> saveResult(context, "Not enough storage to install the update.")
            else -> {
                val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                    ?.take(160)
                    .orEmpty()
                saveResult(context, if (detail.isBlank()) "Android couldn’t install the update." else "Android couldn’t install the update: $detail")
            }
        }
    }

    private fun saveResult(context: Context, message: String) {
        context.getSharedPreferences("melora_settings", Context.MODE_PRIVATE)
            .edit().putString("update_install_status", message).apply()
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "app.melora.inhand.UPDATE_INSTALL_STATUS"
    }
}
