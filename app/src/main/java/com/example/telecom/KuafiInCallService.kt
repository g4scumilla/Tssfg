package com.example.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.example.ui.incall.InCallActivity

class KuafiInCallService : InCallService() {

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            CallManager.onCallUpdated(this@KuafiInCallService, call)
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            CallManager.onCallUpdated(this@KuafiInCallService, call)
        }
    }

    override fun onCreate() {
        super.onCreate()
        CallManager.attachService(this)
    }

    override fun onDestroy() {
        CallManager.detachService(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallManager.attachService(this)
        call.registerCallback(callCallback)
        CallManager.onCallAdded(this, call)

        val intent = Intent(this, InCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callCallback)
        CallManager.onCallRemoved(this, call)
        super.onCallRemoved(call)
    }

    @Deprecated("Overrides framework InCallService audio state callback for broad API compatibility")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        super.onCallAudioStateChanged(audioState)
        CallManager.onAudioStateChanged(audioState)
    }
}
