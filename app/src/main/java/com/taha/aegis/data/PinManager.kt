package com.taha.aegis.data

import android.content.Context

class PinManager(context: Context) {

    private val prefs = Prefs(context)

    fun hasPin(): Boolean = prefs.hasPin

    fun setPin(pin: String) {
        prefs.savePin(PinHasher.create(pin))
    }

    fun verifyPin(pin: String): Boolean {
        val record = prefs.pinRecord ?: return false
        return PinHasher.verify(pin, record)
    }

    fun clearPin() {
        prefs.clearPin()
    }
}
