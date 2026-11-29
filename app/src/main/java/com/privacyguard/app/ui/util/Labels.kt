package com.privacyguard.app.ui.util

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.ui.graphics.vector.ImageVector
import com.privacyguard.app.R
import com.privacyguard.app.domain.PermissionGroup
import com.privacyguard.app.domain.RiskLevel
import com.privacyguard.app.domain.RiskReason

@StringRes
fun RiskLevel.labelRes(): Int = when (this) {
    RiskLevel.LOW -> R.string.risk_low
    RiskLevel.MEDIUM -> R.string.risk_medium
    RiskLevel.HIGH -> R.string.risk_high
    RiskLevel.CRITICAL -> R.string.risk_critical
}

@StringRes
fun PermissionGroup.labelRes(): Int = when (this) {
    PermissionGroup.CAMERA -> R.string.group_camera
    PermissionGroup.MICROPHONE -> R.string.group_microphone
    PermissionGroup.LOCATION -> R.string.group_location
    PermissionGroup.CONTACTS -> R.string.group_contacts
    PermissionGroup.PHONE -> R.string.group_phone
    PermissionGroup.SMS -> R.string.group_sms
    PermissionGroup.CALENDAR -> R.string.group_calendar
    PermissionGroup.MEDIA -> R.string.group_media
    PermissionGroup.STORAGE -> R.string.group_storage
    PermissionGroup.NEARBY -> R.string.group_nearby
    PermissionGroup.NOTIFICATIONS -> R.string.group_notifications
    PermissionGroup.SENSORS -> R.string.group_sensors
    PermissionGroup.CLIPBOARD -> R.string.group_clipboard
}

fun PermissionGroup.icon(): ImageVector = when (this) {
    PermissionGroup.CAMERA -> Icons.Outlined.PhotoCamera
    PermissionGroup.MICROPHONE -> Icons.Outlined.Mic
    PermissionGroup.LOCATION -> Icons.Outlined.LocationOn
    PermissionGroup.CONTACTS -> Icons.Outlined.Contacts
    PermissionGroup.PHONE -> Icons.Outlined.Phone
    PermissionGroup.SMS -> Icons.Outlined.Sms
    PermissionGroup.CALENDAR -> Icons.Outlined.CalendarMonth
    PermissionGroup.MEDIA -> Icons.Outlined.PhotoLibrary
    PermissionGroup.STORAGE -> Icons.Outlined.Folder
    PermissionGroup.NEARBY -> Icons.Outlined.Bluetooth
    PermissionGroup.NOTIFICATIONS -> Icons.Outlined.Notifications
    PermissionGroup.SENSORS -> Icons.Outlined.Sensors
    PermissionGroup.CLIPBOARD -> Icons.Outlined.ContentPaste
}

@StringRes
fun RiskReason.titleRes(): Int = when (this) {
    RiskReason.CAMERA -> R.string.reason_camera
    RiskReason.MICROPHONE -> R.string.reason_microphone
    RiskReason.CAMERA_AND_MICROPHONE -> R.string.reason_camera_and_microphone
    RiskReason.PRECISE_LOCATION -> R.string.reason_precise_location
    RiskReason.APPROXIMATE_LOCATION -> R.string.reason_approximate_location
    RiskReason.BACKGROUND_LOCATION -> R.string.reason_background_location
    RiskReason.CONTACTS -> R.string.reason_contacts
    RiskReason.SMS -> R.string.reason_sms
    RiskReason.CALL_LOG -> R.string.reason_call_log
    RiskReason.PHONE -> R.string.reason_phone
    RiskReason.CALENDAR -> R.string.reason_calendar
    RiskReason.BODY_SENSORS -> R.string.reason_body_sensors
    RiskReason.PHYSICAL_ACTIVITY -> R.string.reason_physical_activity
    RiskReason.MEDIA -> R.string.reason_media
    RiskReason.BROAD_STORAGE -> R.string.reason_broad_storage
    RiskReason.ALL_FILES_ACCESS -> R.string.reason_all_files_access
    RiskReason.NEARBY_DEVICES -> R.string.reason_nearby_devices
    RiskReason.ACCESSIBILITY_SERVICE -> R.string.reason_accessibility_service
    RiskReason.NOTIFICATION_LISTENER -> R.string.reason_notification_listener
    RiskReason.DEVICE_ADMIN -> R.string.reason_device_admin
    RiskReason.VPN_SERVICE -> R.string.reason_vpn_service
    RiskReason.OVERLAY -> R.string.reason_overlay
    RiskReason.INSTALL_PACKAGES -> R.string.reason_install_packages
    RiskReason.USAGE_STATS -> R.string.reason_usage_stats
    RiskReason.SURVEILLANCE_COMBINATION -> R.string.reason_surveillance_combination
    RiskReason.COMMUNICATION_COMBINATION -> R.string.reason_communication_combination
    RiskReason.EXCESSIVE_PERMISSIONS -> R.string.reason_excessive_permissions
    RiskReason.UNEXPECTED_FOR_CATEGORY -> R.string.reason_unexpected_for_category
    RiskReason.LEGACY_TARGET_SDK -> R.string.reason_legacy_target_sdk
    RiskReason.SIDELOADED -> R.string.reason_sideloaded
    RiskReason.SYSTEM_APP -> R.string.reason_system_app
}

@StringRes
fun RiskReason.explanationRes(): Int = when (this) {
    RiskReason.CAMERA -> R.string.reason_camera_desc
    RiskReason.MICROPHONE -> R.string.reason_microphone_desc
    RiskReason.CAMERA_AND_MICROPHONE -> R.string.reason_camera_and_microphone_desc
    RiskReason.PRECISE_LOCATION -> R.string.reason_precise_location_desc
    RiskReason.APPROXIMATE_LOCATION -> R.string.reason_approximate_location_desc
    RiskReason.BACKGROUND_LOCATION -> R.string.reason_background_location_desc
    RiskReason.CONTACTS -> R.string.reason_contacts_desc
    RiskReason.SMS -> R.string.reason_sms_desc
    RiskReason.CALL_LOG -> R.string.reason_call_log_desc
    RiskReason.PHONE -> R.string.reason_phone_desc
    RiskReason.CALENDAR -> R.string.reason_calendar_desc
    RiskReason.BODY_SENSORS -> R.string.reason_body_sensors_desc
    RiskReason.PHYSICAL_ACTIVITY -> R.string.reason_physical_activity_desc
    RiskReason.MEDIA -> R.string.reason_media_desc
    RiskReason.BROAD_STORAGE -> R.string.reason_broad_storage_desc
    RiskReason.ALL_FILES_ACCESS -> R.string.reason_all_files_access_desc
    RiskReason.NEARBY_DEVICES -> R.string.reason_nearby_devices_desc
    RiskReason.ACCESSIBILITY_SERVICE -> R.string.reason_accessibility_service_desc
    RiskReason.NOTIFICATION_LISTENER -> R.string.reason_notification_listener_desc
    RiskReason.DEVICE_ADMIN -> R.string.reason_device_admin_desc
    RiskReason.VPN_SERVICE -> R.string.reason_vpn_service_desc
    RiskReason.OVERLAY -> R.string.reason_overlay_desc
    RiskReason.INSTALL_PACKAGES -> R.string.reason_install_packages_desc
    RiskReason.USAGE_STATS -> R.string.reason_usage_stats_desc
    RiskReason.SURVEILLANCE_COMBINATION -> R.string.reason_surveillance_combination_desc
    RiskReason.COMMUNICATION_COMBINATION -> R.string.reason_communication_combination_desc
    RiskReason.EXCESSIVE_PERMISSIONS -> R.string.reason_excessive_permissions_desc
    RiskReason.UNEXPECTED_FOR_CATEGORY -> R.string.reason_unexpected_for_category_desc
    RiskReason.LEGACY_TARGET_SDK -> R.string.reason_legacy_target_sdk_desc
    RiskReason.SIDELOADED -> R.string.reason_sideloaded_desc
    RiskReason.SYSTEM_APP -> R.string.reason_system_app_desc
}

/** Recommended user action for a factor, or null when no action applies. */
@StringRes
fun RiskReason.recommendationRes(): Int? = when (this) {
    RiskReason.CAMERA, RiskReason.MICROPHONE, RiskReason.CAMERA_AND_MICROPHONE -> R.string.rec_camera_mic
    RiskReason.PRECISE_LOCATION -> R.string.rec_precise_location
    RiskReason.BACKGROUND_LOCATION -> R.string.rec_background_location
    RiskReason.CONTACTS, RiskReason.SMS, RiskReason.CALL_LOG, RiskReason.COMMUNICATION_COMBINATION -> R.string.rec_communication
    RiskReason.ALL_FILES_ACCESS, RiskReason.BROAD_STORAGE -> R.string.rec_storage
    RiskReason.ACCESSIBILITY_SERVICE -> R.string.rec_accessibility
    RiskReason.NOTIFICATION_LISTENER -> R.string.rec_notification_listener
    RiskReason.DEVICE_ADMIN -> R.string.rec_device_admin
    RiskReason.OVERLAY -> R.string.rec_overlay
    RiskReason.INSTALL_PACKAGES -> R.string.rec_install_packages
    RiskReason.SURVEILLANCE_COMBINATION -> R.string.rec_surveillance
    RiskReason.EXCESSIVE_PERMISSIONS, RiskReason.UNEXPECTED_FOR_CATEGORY -> R.string.rec_review_all
    RiskReason.SIDELOADED -> R.string.rec_sideloaded
    else -> null
}
