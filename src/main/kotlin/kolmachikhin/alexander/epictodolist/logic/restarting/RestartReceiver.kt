package kolmachikhin.alexander.epictodolist.logic.restarting

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kolmachikhin.alexander.epictodolist.logic.Core

class RestartReceiver : BroadcastReceiver() {

    @SuppressLint("UnsafeProtectedBroadcastReceiver")
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pendingResult = goAsync()
        Core.with(context) { core ->
            core.restartLogic.restoreSystemState { pendingResult.finish() }
        }
    }
}
