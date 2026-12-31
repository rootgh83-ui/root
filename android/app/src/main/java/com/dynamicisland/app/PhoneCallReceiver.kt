package com.dynamicisland.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

class PhoneCallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                @Suppress("DEPRECATION")
                val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                val callerLabel = if (!incomingNumber.isNullOrBlank()) {
                    incomingNumber
                } else {
                    "مكالمة واردة"
                }
                IslandEventBus.postIncomingCall(
                    CallInfo(
                        key = "telephony_active_call",
                        callerName = callerLabel,
                        subtitle = "مكالمة هاتفية",
                        avatar = null,
                        answerIntent = null,
                        declineIntent = null,
                        isIncoming = true,
                        isSimulated = false
                    )
                )
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                IslandEventBus.postCallAnswered("telephony_active_call")
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                IslandEventBus.postCallEnded("telephony_active_call")
            }
        }
    }
}
