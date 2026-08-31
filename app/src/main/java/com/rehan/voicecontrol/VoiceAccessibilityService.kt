package com.rehan.voicecontrol

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat

class VoiceAccessibilityService : AccessibilityService() {

    companion object {
        const val ACTION_GESTURE = "com.rehan.voicecontrol.ACTION_GESTURE"
        const val ACTION_TAP = "com.rehan.voicecontrol.ACTION_TAP"
        const val ACTION_TYPE = "com.rehan.voicecontrol.ACTION_TYPE"
        const val ACTION_TAP_RESULT = "com.rehan.voicecontrol.ACTION_TAP_RESULT"
        const val ACTION_READ_SCREEN = "com.rehan.voicecontrol.ACTION_READ_SCREEN"
        const val ACTION_SCREEN_READ_RESULT = "com.rehan.voicecontrol.ACTION_SCREEN_READ_RESULT"
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_GESTURE -> {
                    when (intent.getStringExtra("gesture")) {
                        "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
                        "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
                        "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
                    }
                }
                ACTION_TAP -> {
                    val target = intent.getStringExtra("target") ?: return
                    val found = findAndClick(target)
                    sendTapResult(target, found)
                }
                ACTION_TYPE -> {
                    val text = intent.getStringExtra("text") ?: return
                    val found = findFocusedAndType(text)
                    sendTapResult(text, found)
                }
                ACTION_READ_SCREEN -> {
                    val screenText = readScreenText()
                    val resultIntent = Intent(ACTION_SCREEN_READ_RESULT)
                    resultIntent.putExtra("text", screenText)
                    resultIntent.setPackage(context?.packageName)
                    context?.sendBroadcast(resultIntent)
                }
            }
        }
    }

    private fun sendTapResult(target: String, success: Boolean) {
        val resultIntent = Intent(ACTION_TAP_RESULT)
        resultIntent.putExtra("target", target)
        resultIntent.putExtra("success", success)
        resultIntent.setPackage(packageName)
        sendBroadcast(resultIntent)
    }

    private fun findAndClick(targetText: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val node = findNodeByText(root, targetText.lowercase())
        if (node != null) {
            val clickable = findClickableAncestor(node)
            return clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
        }
        return false
    }

    private fun findFocusedAndType(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val arguments = Bundle()
        arguments.putCharSequence(
            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text
        )
        return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
    }

    private fun findNodeByText(node: AccessibilityNodeInfo?, query: String): AccessibilityNodeInfo? {
        if (node == null) return null

        val nodeText = node.text?.toString()?.lowercase() ?: ""
        val nodeDesc = node.contentDescription?.toString()?.lowercase() ?: ""
        if (nodeText.contains(query) || nodeDesc.contains(query) ||
            (query.contains(nodeText) && nodeText.isNotEmpty()) ) {
            return node
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            val result = findNodeByText(child, query)
            if (result != null) return result
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable) return current
            current = current.parent
        }
        return null
    }

    private fun readScreenText(): String {
        val root = rootInActiveWindow ?: return "Screen par kuch nahi mila"
        val sb = StringBuilder()
        collectText(root, sb)
        val result = sb.toString().trim()
        return if (result.isBlank()) "Screen par koi text nahi mila" else result
    }

    private fun collectText(node: AccessibilityNodeInfo?, sb: StringBuilder) {
        if (node == null) return
        val text = node.text?.toString()
        if (!text.isNullOrBlank()) {
            sb.append(text).append(". ")
        }
        for (i in 0 until node.childCount) {
            collectText(node.getChild(i), sb)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter().apply {
            addAction(ACTION_GESTURE)
            addAction(ACTION_TAP)
            addAction(ACTION_TYPE)
            addAction(ACTION_READ_SCREEN)
        }
        ContextCompat.registerReceiver(
            this,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(receiver)
    }
}
