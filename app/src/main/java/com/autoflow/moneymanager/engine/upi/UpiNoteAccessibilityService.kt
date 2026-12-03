package com.autoflow.moneymanager.engine.upi

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.SettingsManager

/**
 * Strictly opt-in AccessibilityService scoped exclusively to allowed UPI & banking apps.
 * Reads only the user's non-sensitive payment memo/note box paired with the active screen amount
 * and stores it temporarily in RAM ([UpiNoteBuffer]) until the debit SMS arrives.
 */
class UpiNoteAccessibilityService : AccessibilityService() {

    private data class CandidateEdit(
        val text: String,
        val hint: String,
        val viewId: String,
        val isExplicitMemo: Boolean,
        val isFocused: Boolean
    )

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val pkg = ev.packageName?.toString() ?: return

        val app = applicationContext as? MoneyManagerApp
        val settings = (app?.settingsManager ?: SettingsManager(applicationContext)).settings.value
        if (!settings.upiNoteCaptureEnabled) return
        if (!UpiAppCatalog.isPackageAllowed(pkg, settings.customUpiPackages)) return

        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        try {
            val screenTexts = mutableListOf<String>()
            val candidates = mutableListOf<CandidateEdit>()
            val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
            queue.add(root to 0)

            var visited = 0
            while (queue.isNotEmpty() && visited < 260) {
                val (node, depth) = queue.removeFirst()
                visited++

                val cls = node.className?.toString().orEmpty()
                val rawText = node.text?.toString().orEmpty()
                val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    node.hintText?.toString().orEmpty()
                } else ""
                val contentDesc = node.contentDescription?.toString().orEmpty()
                val viewId = node.viewIdResourceName.orEmpty()
                val isHintShown = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    node.isShowingHintText
                } else false

                if (!node.isPassword && rawText.isNotBlank() && !isHintShown) {
                    screenTexts.add(rawText)
                }
                if (contentDesc.isNotBlank()) {
                    screenTexts.add(contentDesc)
                }

                val isEdit = node.isEditable || cls.endsWith("EditText", ignoreCase = true)
                if (isEdit && !isHintShown) {
                    val effectiveHint = hint.ifBlank { contentDesc }
                    if (!UpiNoteBuffer.shouldIgnoreField(rawText, effectiveHint, viewId, node.isPassword)) {
                        candidates.add(
                            CandidateEdit(
                                text = rawText,
                                hint = effectiveHint,
                                viewId = viewId,
                                isExplicitMemo = UpiNoteBuffer.isExplicitMemoField(effectiveHint, viewId),
                                isFocused = node.isFocused
                            )
                        )
                    } else if (ev.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED &&
                        rawText.isBlank() &&
                        UpiNoteBuffer.isExplicitMemoField(effectiveHint, viewId)
                    ) {
                        UpiNoteBuffer.clearDraftForPackage(pkg)
                    }
                }

                if (depth < 20) {
                    val count = node.childCount.coerceAtMost(32)
                    for (i in 0 until count) {
                        node.getChild(i)?.let { child ->
                            queue.add(child to (depth + 1))
                        }
                    }
                }
            }

            val bestNote = candidates.firstOrNull { it.isExplicitMemo }
                ?: candidates.firstOrNull { it.isFocused && UpiNoteBuffer.hasPaymentContext(screenTexts) }

            if (bestNote != null) {
                val amount = UpiNoteBuffer.extractBestAmount(screenTexts)
                UpiNoteBuffer.recordNote(
                    note = bestNote.text,
                    amount = amount,
                    packageName = pkg
                )
            }
        } catch (_: Exception) {
            // Never crash accessibility service on transient UI node errors
        }
    }

    override fun onInterrupt() = Unit

    companion object {
        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, UpiNoteAccessibilityService::class.java).flattenToString()
            val shortExpected = ComponentName(context, UpiNoteAccessibilityService::class.java).flattenToShortString()
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(":").any {
                it.equals(expected, ignoreCase = true) || it.equals(shortExpected, ignoreCase = true)
            }
        }

        fun openAccessibilitySettings(context: Context) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }

        fun openAppDetailsForRestrictedSettings(context: Context) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
