package com.privacyguard.app.domain

/** User-facing permission groups shown in the Permission Control Center. */
enum class PermissionGroup {
    CAMERA, MICROPHONE, LOCATION, CONTACTS, PHONE, SMS, CALENDAR,
    MEDIA, STORAGE, NEARBY, NOTIFICATIONS, SENSORS, CLIPBOARD,
}

/** Permission name constants as plain strings so the domain layer has no Android dependency. */
object Perm {
    const val INTERNET = "android.permission.INTERNET"
    const val CAMERA = "android.permission.CAMERA"
    const val RECORD_AUDIO = "android.permission.RECORD_AUDIO"
    const val FINE_LOCATION = "android.permission.ACCESS_FINE_LOCATION"
    const val COARSE_LOCATION = "android.permission.ACCESS_COARSE_LOCATION"
    const val BACKGROUND_LOCATION = "android.permission.ACCESS_BACKGROUND_LOCATION"
    const val READ_CONTACTS = "android.permission.READ_CONTACTS"
    const val WRITE_CONTACTS = "android.permission.WRITE_CONTACTS"
    const val GET_ACCOUNTS = "android.permission.GET_ACCOUNTS"
    const val READ_PHONE_STATE = "android.permission.READ_PHONE_STATE"
    const val READ_PHONE_NUMBERS = "android.permission.READ_PHONE_NUMBERS"
    const val CALL_PHONE = "android.permission.CALL_PHONE"
    const val ANSWER_PHONE_CALLS = "android.permission.ANSWER_PHONE_CALLS"
    const val READ_CALL_LOG = "android.permission.READ_CALL_LOG"
    const val WRITE_CALL_LOG = "android.permission.WRITE_CALL_LOG"
    const val PROCESS_OUTGOING_CALLS = "android.permission.PROCESS_OUTGOING_CALLS"
    const val ADD_VOICEMAIL = "com.android.voicemail.permission.ADD_VOICEMAIL"
    const val USE_SIP = "android.permission.USE_SIP"
    const val ACCEPT_HANDOVER = "android.permission.ACCEPT_HANDOVER"
    const val SEND_SMS = "android.permission.SEND_SMS"
    const val RECEIVE_SMS = "android.permission.RECEIVE_SMS"
    const val READ_SMS = "android.permission.READ_SMS"
    const val RECEIVE_WAP_PUSH = "android.permission.RECEIVE_WAP_PUSH"
    const val RECEIVE_MMS = "android.permission.RECEIVE_MMS"
    const val READ_CALENDAR = "android.permission.READ_CALENDAR"
    const val WRITE_CALENDAR = "android.permission.WRITE_CALENDAR"
    const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
    const val READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
    const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
    const val ACCESS_MEDIA_LOCATION = "android.permission.ACCESS_MEDIA_LOCATION"
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val WRITE_EXTERNAL_STORAGE = "android.permission.WRITE_EXTERNAL_STORAGE"
    const val MANAGE_EXTERNAL_STORAGE = "android.permission.MANAGE_EXTERNAL_STORAGE"
    const val BLUETOOTH_SCAN = "android.permission.BLUETOOTH_SCAN"
    const val BLUETOOTH_CONNECT = "android.permission.BLUETOOTH_CONNECT"
    const val BLUETOOTH_ADVERTISE = "android.permission.BLUETOOTH_ADVERTISE"
    const val NEARBY_WIFI_DEVICES = "android.permission.NEARBY_WIFI_DEVICES"
    const val UWB_RANGING = "android.permission.UWB_RANGING"
    const val POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"
    const val BODY_SENSORS = "android.permission.BODY_SENSORS"
    const val BODY_SENSORS_BACKGROUND = "android.permission.BODY_SENSORS_BACKGROUND"
    const val ACTIVITY_RECOGNITION = "android.permission.ACTIVITY_RECOGNITION"
    const val HIGH_SAMPLING_RATE_SENSORS = "android.permission.HIGH_SAMPLING_RATE_SENSORS"
    const val SYSTEM_ALERT_WINDOW = "android.permission.SYSTEM_ALERT_WINDOW"
    const val REQUEST_INSTALL_PACKAGES = "android.permission.REQUEST_INSTALL_PACKAGES"
    const val PACKAGE_USAGE_STATS = "android.permission.PACKAGE_USAGE_STATS"
}

/**
 * Pseudo-permissions stored in snapshots so that newly enabled special access
 * (accessibility, notification access, device admin) is detected like a permission change.
 */
object SpecialTokens {
    const val PREFIX = "wardrion.special."
    const val ACCESSIBILITY = PREFIX + "ACCESSIBILITY"
    const val NOTIFICATION_LISTENER = PREFIX + "NOTIFICATION_LISTENER"
    const val DEVICE_ADMIN = PREFIX + "DEVICE_ADMIN"

    fun isToken(p: String) = p.startsWith(PREFIX)

    fun of(s: SpecialAccess): Set<String> = buildSet {
        if (s.accessibilityEnabled) add(ACCESSIBILITY)
        if (s.notificationListenerEnabled) add(NOTIFICATION_LISTENER)
        if (s.deviceAdminActive) add(DEVICE_ADMIN)
    }
}

object PermissionCatalog {

    private val groups: Map<String, PermissionGroup> = buildMap {
        fun add(group: PermissionGroup, vararg permissions: String) =
            permissions.forEach { put(it, group) }

        add(PermissionGroup.CAMERA, Perm.CAMERA)
        add(PermissionGroup.MICROPHONE, Perm.RECORD_AUDIO)
        add(PermissionGroup.LOCATION, Perm.FINE_LOCATION, Perm.COARSE_LOCATION, Perm.BACKGROUND_LOCATION)
        add(PermissionGroup.CONTACTS, Perm.READ_CONTACTS, Perm.WRITE_CONTACTS, Perm.GET_ACCOUNTS)
        add(
            PermissionGroup.PHONE, Perm.READ_PHONE_STATE, Perm.READ_PHONE_NUMBERS, Perm.CALL_PHONE,
            Perm.ANSWER_PHONE_CALLS, Perm.READ_CALL_LOG, Perm.WRITE_CALL_LOG, Perm.PROCESS_OUTGOING_CALLS,
            Perm.ADD_VOICEMAIL, Perm.USE_SIP, Perm.ACCEPT_HANDOVER,
        )
        add(PermissionGroup.SMS, Perm.SEND_SMS, Perm.RECEIVE_SMS, Perm.READ_SMS, Perm.RECEIVE_WAP_PUSH, Perm.RECEIVE_MMS)
        add(PermissionGroup.CALENDAR, Perm.READ_CALENDAR, Perm.WRITE_CALENDAR)
        add(
            PermissionGroup.MEDIA, Perm.READ_MEDIA_IMAGES, Perm.READ_MEDIA_VIDEO, Perm.READ_MEDIA_AUDIO,
            Perm.READ_MEDIA_VISUAL_USER_SELECTED, Perm.ACCESS_MEDIA_LOCATION,
        )
        add(PermissionGroup.STORAGE, Perm.READ_EXTERNAL_STORAGE, Perm.WRITE_EXTERNAL_STORAGE, Perm.MANAGE_EXTERNAL_STORAGE)
        add(
            PermissionGroup.NEARBY, Perm.BLUETOOTH_SCAN, Perm.BLUETOOTH_CONNECT, Perm.BLUETOOTH_ADVERTISE,
            Perm.NEARBY_WIFI_DEVICES, Perm.UWB_RANGING,
        )
        add(PermissionGroup.NOTIFICATIONS, Perm.POST_NOTIFICATIONS)
        add(
            PermissionGroup.SENSORS, Perm.BODY_SENSORS, Perm.BODY_SENSORS_BACKGROUND,
            Perm.ACTIVITY_RECOGNITION, Perm.HIGH_SAMPLING_RATE_SENSORS,
        )
        // CLIPBOARD has no grantable permission: Android 10+ blocks background clipboard reads
        // for ordinary apps, and no public API reveals which app read the clipboard.
    }

    /** Permissions that are not runtime ("dangerous") even though they are catalogued. */
    private val nonRuntime = setOf(Perm.MANAGE_EXTERNAL_STORAGE, Perm.HIGH_SAMPLING_RATE_SENSORS)

    fun groupOf(permission: String): PermissionGroup? = groups[permission]

    fun permissionsIn(group: PermissionGroup): Set<String> =
        groups.filterValues { it == group }.keys

    /** Used only when the platform cannot resolve a permission's protection level. */
    fun isRuntimeFallback(permission: String): Boolean =
        permission in groups && permission !in nonRuntime

    /** Sensitive permissions trigger change alerts when newly granted. */
    fun isSensitive(permission: String): Boolean =
        SpecialTokens.isToken(permission) || (permission in groups && permission != Perm.POST_NOTIFICATIONS)

    fun shortName(permission: String): String = permission.substringAfterLast('.')
}
