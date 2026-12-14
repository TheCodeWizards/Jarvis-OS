package com.jarvisos.assistant.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

class DeviceControlAccessibilityService : AccessibilityService() {

    private data class PendingAutoAction(
        val targetPackages: Set<String>,
        val labelCandidates: List<String>,
        val viewIdCandidates: List<String>,
        val matchFirstVideoCard: Boolean = false,
        val expiresAtMs: Long,
        val minTriggerAtMs: Long
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var pendingAutoAction: PendingAutoAction? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isRunning.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pending = pendingAutoAction ?: return
        val now = System.currentTimeMillis()
        if (now > pending.expiresAtMs) {
            pendingAutoAction = null
            return
        }
        if (now < pending.minTriggerAtMs) {
            return
        }
        val pkg = event?.packageName?.toString()
        if (pending.targetPackages.isNotEmpty() && pkg != null && pkg !in pending.targetPackages) {
            return
        }
        tryExecutePendingAutoAction(pending)
    }

    override fun onInterrupt() {
        // No persistent resources to release here.
    }

    override fun onDestroy() {
        pendingAutoAction = null
        mainHandler.removeCallbacksAndMessages(null)
        _isRunning.value = false
        instanceRef = null
        super.onDestroy()
    }

    fun scheduleAutoClick(
        targetPackages: Set<String>,
        labelCandidates: List<String>,
        viewIdCandidates: List<String> = emptyList(),
        initialDelayMs: Long = 900L,
        timeoutMs: Long = 7000L
    ) {
        val now = System.currentTimeMillis()
        val action = PendingAutoAction(
            targetPackages = targetPackages,
            labelCandidates = labelCandidates,
            viewIdCandidates = viewIdCandidates,
            matchFirstVideoCard = false,
            expiresAtMs = now + timeoutMs,
            minTriggerAtMs = now + initialDelayMs
        )
        pendingAutoAction = action
        schedulePollingCheck(action, initialDelayMs)
    }

    fun scheduleYouTubeTopVideoClick(
        initialDelayMs: Long = 1800L,
        timeoutMs: Long = 8000L
    ) {
        val now = System.currentTimeMillis()
        val action = PendingAutoAction(
            targetPackages = setOf("com.google.android.youtube"),
            labelCandidates = emptyList(),
            viewIdCandidates = emptyList(),
            matchFirstVideoCard = true,
            expiresAtMs = now + timeoutMs,
            minTriggerAtMs = now + initialDelayMs
        )
        pendingAutoAction = action
        schedulePollingCheck(action, initialDelayMs)
    }

    private fun schedulePollingCheck(action: PendingAutoAction, delayMs: Long) {
        mainHandler.postDelayed({
            val current = pendingAutoAction ?: return@postDelayed
            if (current !== action) return@postDelayed
            val now = System.currentTimeMillis()
            if (now > current.expiresAtMs) {
                pendingAutoAction = null
                return@postDelayed
            }
            if (!tryExecutePendingAutoAction(current)) {
                schedulePollingCheck(current, 450L)
            }
        }, delayMs)
    }

    private fun tryExecutePendingAutoAction(action: PendingAutoAction): Boolean {
        val roots = collectRoots()
        if (roots.isEmpty()) return false

        if (action.matchFirstVideoCard) {
            for (root in roots) {
                val pkg = root.packageName?.toString()
                if (pkg == "com.google.android.youtube") {
                    val videoNode = findFirstYouTubeVideoNode(root)
                    if (videoNode != null && clickNodeOrAncestor(videoNode)) {
                        pendingAutoAction = null
                        return true
                    }
                }
            }
            return false
        }

        for (viewId in action.viewIdCandidates) {
            for (root in roots) {
                val matched = findNodeByViewId(root, viewId)
                if (matched != null && clickNodeOrAncestor(matched)) {
                    pendingAutoAction = null
                    return true
                }
            }
        }

        for (label in action.labelCandidates) {
            for (root in roots) {
                val pkg = root.packageName?.toString()
                if (action.targetPackages.isNotEmpty() && pkg != null && pkg !in action.targetPackages) {
                    continue
                }
                val matched = findNodeByTextOrDesc(root, label, exactFirst = true)
                if (matched != null && clickNodeOrAncestor(matched)) {
                    pendingAutoAction = null
                    return true
                }
            }
        }
        return false
    }

    /**
     * Dumps a compact text snapshot of the currently active screen hierarchy for Gemini / debugging.
     */
    fun dumpScreenSummary(maxNodes: Int = 65): String {
        val roots = collectRoots()
        if (roots.isEmpty()) {
            return "No active window hierarchy available."
        }
        val sb = StringBuilder()
        var count = 0
        val activePkg = roots.firstOrNull()?.packageName?.toString() ?: "unknown"
        sb.appendLine("ActivePackage: $activePkg")

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || count >= maxNodes) return
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val viewId = node.viewIdResourceName?.substringAfterLast("/")?.trim().orEmpty()
            val isImportant = text.isNotEmpty() || desc.isNotEmpty() || node.isEditable || node.isClickable

            if (isImportant) {
                val flags = buildList {
                    if (node.isClickable) add("clickable")
                    if (node.isEditable) add("editable")
                    if (node.isScrollable) add("scrollable")
                    if (node.isFocused) add("focused")
                }.joinToString(",")

                val labelParts = buildList {
                    if (text.isNotEmpty()) add("text=\"${text.take(80)}\"")
                    if (desc.isNotEmpty() && desc != text) add("desc=\"${desc.take(80)}\"")
                    if (viewId.isNotEmpty()) add("id=$viewId")
                    if (flags.isNotEmpty()) add("[$flags]")
                }
                if (labelParts.isNotEmpty()) {
                    sb.appendLine("  ".repeat(depth.coerceAtMost(4)) + "- " + labelParts.joinToString(" "))
                    count++
                }
            }

            for (i in 0 until node.childCount) {
                if (count >= maxNodes) break
                traverse(node.getChild(i), depth + 1)
            }
        }

        for (root in roots) {
            traverse(root, 0)
            if (count >= maxNodes) break
        }
        return sb.toString().trim()
    }

    fun findAndClick(targetTextOrDesc: String?, viewId: String?): Boolean {
        val roots = collectRoots()
        if (roots.isEmpty()) return false

        if (!viewId.isNullOrBlank()) {
            for (root in roots) {
                val node = findNodeByViewId(root, viewId.trim())
                if (node != null && clickNodeOrAncestor(node)) {
                    return true
                }
            }
        }

        if (!targetTextOrDesc.isNullOrBlank()) {
            val query = targetTextOrDesc.trim()
            for (root in roots) {
                val node = findNodeByTextOrDesc(root, query, exactFirst = true)
                if (node != null && clickNodeOrAncestor(node)) {
                    return true
                }
            }
        }
        return false
    }

    fun findAndType(fieldHint: String?, textToType: String): Boolean {
        val roots = collectRoots()
        if (roots.isEmpty()) return false

        val editableNodes = mutableListOf<AccessibilityNodeInfo>()
        for (root in roots) {
            collectEditableNodes(root, editableNodes)
        }
        if (editableNodes.isEmpty()) return false

        val targetNode: AccessibilityNodeInfo = if (!fieldHint.isNullOrBlank()) {
            val hintLower = fieldHint.trim().lowercase()
            editableNodes.firstOrNull { node ->
                val t = node.text?.toString()?.lowercase().orEmpty()
                val d = node.contentDescription?.toString()?.lowercase().orEmpty()
                val h = node.hintText?.toString()?.lowercase().orEmpty()
                val id = node.viewIdResourceName?.lowercase().orEmpty()
                t.contains(hintLower) || d.contains(hintLower) || h.contains(hintLower) || id.contains(hintLower)
            } ?: editableNodes.firstOrNull { it.isFocused } ?: editableNodes.first()
        } else {
            editableNodes.firstOrNull { it.isFocused } ?: editableNodes.first()
        }

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, textToType)
        }
        return targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun scroll(direction: String): Boolean {
        val dir = direction.trim().lowercase()
        val roots = collectRoots()
        val forward = dir == "down" || dir == "right"

        for (root in roots) {
            val scrollable = findFirstScrollable(root)
            if (scrollable != null) {
                val action = if (forward) {
                    AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                } else {
                    AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                }
                if (scrollable.performAction(action)) {
                    return true
                }
            }
        }

        // Gesture fallback
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val cy = dm.heightPixels / 2f
        val path = Path()
        when (dir) {
            "up" -> {
                path.moveTo(cx, dm.heightPixels * 0.30f)
                path.lineTo(cx, dm.heightPixels * 0.78f)
            }
            "left" -> {
                path.moveTo(dm.widthPixels * 0.20f, cy)
                path.lineTo(dm.widthPixels * 0.85f, cy)
            }
            "right" -> {
                path.moveTo(dm.widthPixels * 0.85f, cy)
                path.lineTo(dm.widthPixels * 0.20f, cy)
            }
            else -> { // down
                path.moveTo(cx, dm.heightPixels * 0.75f)
                path.lineTo(cx, dm.heightPixels * 0.25f)
            }
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 320L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun performGlobal(action: String): Boolean {
        val code = when (action.trim().lowercase()) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents", "recent", "overview" -> GLOBAL_ACTION_RECENTS
            "notifications", "notification" -> GLOBAL_ACTION_NOTIFICATIONS
            "quick_settings", "quicksettings" -> GLOBAL_ACTION_QUICK_SETTINGS
            "power" -> GLOBAL_ACTION_POWER_DIALOG
            else -> return false
        }
        return performGlobalAction(code)
    }

    private fun collectRoots(): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        rootInActiveWindow?.let { result.add(it) }
        try {
            for (window in windows) {
                val root = window.root
                if (root != null && result.none { it == root }) {
                    result.add(root)
                }
            }
        } catch (_: Exception) {
            // Some OEMs throw if window list transitions mid-call
        }
        return result
    }

    private fun findNodeByViewId(root: AccessibilityNodeInfo, targetId: String): AccessibilityNodeInfo? {
        val direct = root.findAccessibilityNodeInfosByViewId(targetId)
        if (!direct.isNullOrEmpty()) return direct.first()

        val suffix = targetId.substringAfterLast("/").lowercase()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val id = node.viewIdResourceName?.lowercase().orEmpty()
            if (id.isNotEmpty() && (id == targetId.lowercase() || id.endsWith("/$suffix"))) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findNodeByTextOrDesc(
        root: AccessibilityNodeInfo,
        query: String,
        exactFirst: Boolean
    ): AccessibilityNodeInfo? {
        val needle = query.lowercase()
        var partialClickable: AccessibilityNodeInfo? = null
        var partialAny: AccessibilityNodeInfo? = null

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()

            if (exactFirst && (text == needle || desc == needle)) {
                return node
            }
            if ((text.contains(needle) || desc.contains(needle))) {
                if (node.isClickable && partialClickable == null) {
                    partialClickable = node
                } else if (partialAny == null) {
                    partialAny = node
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return partialClickable ?: partialAny
    }

    private fun findFirstYouTubeVideoNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val viewId = node.viewIdResourceName?.lowercase().orEmpty()
            val cls = node.className?.toString().orEmpty()

            val looksLikeVideoDesc = desc.length > 18 &&
                (desc.contains("minute") || desc.contains("second") || desc.contains("hour") ||
                    desc.contains("view") || desc.contains("ago") || desc.contains("play video")) &&
                !desc.contains("navigate up") &&
                !desc.contains("search") &&
                !desc.contains("filter") &&
                !desc.contains("shorts")

            val looksLikeVideoId = viewId.contains("video_info_view") ||
                viewId.contains("thumbnail") ||
                viewId.contains("title_and_metadata")

            if ((looksLikeVideoDesc || looksLikeVideoId) &&
                !cls.contains("EditText")
            ) {
                return node
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun collectEditableNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<AccessibilityNodeInfo>
    ) {
        if (node.isEditable && node.isVisibleToUser) {
            out.add(node)
        }
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { collectEditableNodes(it, out) }
        }
    }

    private fun findFirstScrollable(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isScrollable && node.isVisibleToUser) {
                return node
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun clickNodeOrAncestor(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) {
                if (current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
            }
            current = current.parent
            depth++
        }
        // Fallback: dispatch tap gesture at center of node bounds
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty && rect.centerX() > 0 && rect.centerY() > 0) {
            val path = Path().apply {
                moveTo(rect.centerX().toFloat(), rect.centerY().toFloat())
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 60L))
                .build()
            return dispatchGesture(gesture, null, null)
        }
        return false
    }

    companion object {
        @Volatile
        private var instanceRef: WeakReference<DeviceControlAccessibilityService>? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun getInstance(): DeviceControlAccessibilityService? = instanceRef?.get()
    }
}
