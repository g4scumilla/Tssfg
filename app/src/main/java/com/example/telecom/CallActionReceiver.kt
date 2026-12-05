package com.example.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ANSWER -> CallManager.answer()
            ACTION_DECLINE -> CallManager.reject()
            ACTION_HANGUP -> CallManager.disconnect()
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.kuafi.phone.action.ANSWER_CALL"
        const val ACTION_DECLINE = "com.kuafi.phone.action.DECLINE_CALL"
        const val ACTION_HANGUP = "com.kuafi.phone.action.HANGUP_CALL"
    }
}
