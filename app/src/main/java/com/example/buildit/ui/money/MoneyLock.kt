package com.example.buildit.ui.money

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import com.example.buildit.R

/** The phone's own fingerprint or PIN. Nothing about it is stored by the app. */
internal fun canLock(context: Context): Boolean = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

internal fun askToUnlock(context: Context, onUnlocked: () -> Unit) {
    BiometricPrompt.Builder(context)
        .setTitle(context.getString(R.string.money_unlock_title))
        .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        .build()
        .authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = onUnlocked()
        })
}
