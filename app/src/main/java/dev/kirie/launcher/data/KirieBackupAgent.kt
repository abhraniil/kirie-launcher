package dev.kirie.launcher.data

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.content.Context
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Android's own backup copies Kirie's files to a new phone. The one thing it can't carry over is
 * the ids of the app widgets on the home screen, which only meant something on the old install.
 * This notes that a restore happened, so they can be offered again on the next start.
 */
class KirieBackupAgent : BackupAgent() {
    // Android copies the files itself (fullBackupOnly), so there is nothing to do here.
    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onRestoreFinished() {
        marker(this).createNewFile()
    }

    companion object {
        /** Exists from a restore until the widgets have been dealt with. Never backed up itself. */
        fun marker(context: Context) = File(context.noBackupFilesDir, "restored")
    }
}
