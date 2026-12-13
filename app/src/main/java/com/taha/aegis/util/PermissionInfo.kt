package com.taha.aegis.util

import android.Manifest

data class PermissionInfo(
    val permission: String,
    val title: String,
    val description: String,
    val severity: Int
)

val NOTABLE_PERMISSIONS = listOf(
    PermissionInfo(
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "Accessibility control",
        "Can read everything on screen and perform taps and gestures.",
        3
    ),
    PermissionInfo(
        Manifest.permission.READ_SMS,
        "Read text messages",
        "Can read your SMS, including one-time bank and login codes.",
        3
    ),
    PermissionInfo(
        Manifest.permission.RECEIVE_SMS,
        "Receive text messages",
        "Can read incoming SMS messages as they arrive.",
        3
    ),
    PermissionInfo(
        Manifest.permission.SEND_SMS,
        "Send text messages",
        "Can send SMS from your number, potentially costing money.",
        3
    ),
    PermissionInfo(
        "android.permission.BIND_DEVICE_ADMIN",
        "Device administration",
        "Can lock or wipe the phone and change security policy.",
        3
    ),
    PermissionInfo(
        Manifest.permission.READ_CALL_LOG,
        "Read call history",
        "Can see who called you and when.",
        2
    ),
    PermissionInfo(
        Manifest.permission.REQUEST_INSTALL_PACKAGES,
        "Install other apps",
        "Can install APKs, bypassing the Play Store review.",
        3
    ),
    PermissionInfo(
        "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
        "Read notifications",
        "Can read notifications, including message previews.",
        3
    ),
    PermissionInfo(
        Manifest.permission.SYSTEM_ALERT_WINDOW,
        "Draw over other apps",
        "Can show overlays on top of other apps, a common phishing trick.",
        2
    ),
    PermissionInfo(
        Manifest.permission.MANAGE_EXTERNAL_STORAGE,
        "Manage all files",
        "Can read and modify every file on shared storage.",
        2
    ),
    PermissionInfo(
        "android.permission.PACKAGE_USAGE_STATS",
        "Usage access",
        "Can see which apps you use and when.",
        2
    ),
    PermissionInfo(
        Manifest.permission.RECORD_AUDIO,
        "Microphone",
        "Can record audio while running.",
        2
    ),
    PermissionInfo(
        Manifest.permission.CAMERA,
        "Camera",
        "Can take photos and video while running.",
        2
    ),
    PermissionInfo(
        Manifest.permission.ACCESS_FINE_LOCATION,
        "Precise location",
        "Can determine your exact location.",
        2
    ),
    PermissionInfo(
        Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        "Background location",
        "Can track location even when the app is closed.",
        3
    ),
    PermissionInfo(
        Manifest.permission.READ_CONTACTS,
        "Read contacts",
        "Can copy your contact list.",
        2
    ),
    PermissionInfo(
        Manifest.permission.WRITE_CONTACTS,
        "Modify contacts",
        "Can change or delete your contacts.",
        2
    ),
    PermissionInfo(
        Manifest.permission.READ_PHONE_STATE,
        "Phone status",
        "Can read phone number, network and call state.",
        1
    ),
    PermissionInfo(
        Manifest.permission.CALL_PHONE,
        "Make calls",
        "Can place calls without asking.",
        2
    ),
    PermissionInfo(
        Manifest.permission.WRITE_SETTINGS,
        "Modify system settings",
        "Can change ringtone, brightness and other settings.",
        2
    ),
    PermissionInfo(
        Manifest.permission.READ_CALENDAR,
        "Read calendar",
        "Can read your calendar events.",
        1
    ),
    PermissionInfo(
        Manifest.permission.BODY_SENSORS,
        "Body sensors",
        "Can read heart-rate and fitness sensors.",
        1
    ),
    PermissionInfo(
        Manifest.permission.READ_EXTERNAL_STORAGE,
        "Read storage",
        "Can read photos and files on shared storage.",
        1
    )
)

fun notablePermissionsFor(permissions: List<String>): List<PermissionInfo> =
    permissions.mapNotNull { permission ->
        NOTABLE_PERMISSIONS.firstOrNull { it.permission == permission }
    }.sortedByDescending { it.severity }

fun permissionInfoOf(permission: String): PermissionInfo =
    NOTABLE_PERMISSIONS.firstOrNull { it.permission == permission }
        ?: PermissionInfo(
            permission,
            permission.substringAfterLast('.'),
            "Standard Android permission.",
            0
        )
