package com.privacyguard.app.domain

data class SnapshotData(
    val packageName: String,
    val label: String,
    val versionCode: Long,
    val granted: Set<String>,
)

data class PermissionDelta(
    val packageName: String,
    val label: String,
    val permission: String,
    /** true = newly granted, false = revoked. */
    val granted: Boolean,
)

data class DiffResult(
    val installed: List<SnapshotData>,
    val removed: List<SnapshotData>,
    val updated: List<SnapshotData>,
    val permissionChanges: List<PermissionDelta>,
) {
    val isEmpty get() = installed.isEmpty() && removed.isEmpty() && updated.isEmpty() && permissionChanges.isEmpty()

    companion object {
        val EMPTY = DiffResult(emptyList(), emptyList(), emptyList(), emptyList())
    }
}

/**
 * Compares two permission snapshots. Android has no public callback for another app's permission
 * changes, so monitoring works by periodic comparison (WorkManager) — see MonitorWorker.
 */
object ChangeDetector {
    fun diff(previous: Map<String, SnapshotData>, current: List<SnapshotData>): DiffResult {
        val currentByPkg = current.associateBy { it.packageName }
        val installed = current.filter { it.packageName !in previous }
        val removed = previous.values.filter { it.packageName !in currentByPkg }
        val updated = current.filter { c -> previous[c.packageName]?.let { it.versionCode != c.versionCode } == true }
        val changes = buildList {
            for (c in current) {
                val old = previous[c.packageName] ?: continue
                (c.granted - old.granted).sorted().forEach { add(PermissionDelta(c.packageName, c.label, it, true)) }
                (old.granted - c.granted).sorted().forEach { add(PermissionDelta(c.packageName, c.label, it, false)) }
            }
        }
        return DiffResult(installed, removed, updated, changes)
    }
}
