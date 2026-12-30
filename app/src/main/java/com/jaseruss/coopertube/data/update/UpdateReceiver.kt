package com.jaseruss.coopertube.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaseruss.coopertube.CooperTubeApp

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        (context.applicationContext as CooperTubeApp).container.updater.onInstallResult(intent)
    }
}
