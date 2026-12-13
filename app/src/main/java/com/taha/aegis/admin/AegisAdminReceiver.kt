package com.taha.aegis.admin

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.taha.aegis.R

class AegisAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "Aegis can now lock this device remotely.", Toast.LENGTH_SHORT).show()
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Toast.makeText(context, "Device admin disabled.", Toast.LENGTH_SHORT).show()
    }
}

object AdminManager {

    fun component(context: Context): ComponentName =
        ComponentName(context, AegisAdminReceiver::class.java)

    fun isActive(context: Context): Boolean = runCatching {
        context.getSystemService(android.app.admin.DevicePolicyManager::class.java)
            .isAdminActive(component(context))
    }.getOrDefault(false)

    fun activationIntent(context: Context): Intent =
        Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(
                android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                component(context)
            )
            .putExtra(
                android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                context.getString(R.string.device_admin_description)
            )

    fun deactivate(context: Context) {
        runCatching {
            context.getSystemService(android.app.admin.DevicePolicyManager::class.java)
                .removeActiveAdmin(component(context))
        }
    }

    fun lockNow(context: Context): Boolean {
        if (!isActive(context)) return false
        return runCatching {
            context.getSystemService(android.app.admin.DevicePolicyManager::class.java).lockNow()
            true
        }.getOrDefault(false)
    }
}
