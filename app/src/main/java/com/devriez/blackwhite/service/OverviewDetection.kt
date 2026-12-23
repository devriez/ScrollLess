package com.devriez.blackwhite.service

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

// Check visible UI structure only. Never read labels, screen text or thumbnails.
internal fun overviewEvidence(root: AccessibilityNodeInfo, activityWindow: Int, activityPackage: String?, activityClass: String?): String? {
    val signals = OverviewSignals()
    if (activityWindow == root.windowId && activityPackage == root.packageName?.toString()) {
        signals.activityHint(activityClass)
    }
    var budget = 90
    fun visit(node: AccessibilityNodeInfo, depth: Int) {
        if (--budget < 0 || depth > 12 || !node.isVisibleToUser) return
        signals.add(node.viewIdResourceName, node.className?.toString())
        for (index in 0 until node.childCount.coerceAtMost(32)) {
            if (budget <= 0) break
            val child = node.getChild(index) ?: continue
            try {
                visit(child, depth + 1)
            } finally {
                child.releaseNode()
            }
        }
    }
    visit(root, 0)
    return signals.evidence
}

// Android 13 removed node pooling. Older releases still require callers to recycle nodes.
@Suppress("DEPRECATION")
internal fun AccessibilityNodeInfo.releaseNode() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) recycle()
}

internal fun AccessibilityNodeInfo.readPackageName(): String? = try {
    packageName?.toString()
} finally {
    releaseNode()
}
