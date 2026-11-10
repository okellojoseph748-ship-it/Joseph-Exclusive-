package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.repository.BingwaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class UssdAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(Dispatchers.IO)
    private lateinit var repository: BingwaRepository

    companion object {
        @Volatile
        var isLearnMode: Boolean = false

        @Volatile
        var learningOfferId: Long? = null

        val capturedPrompts = mutableListOf<String>()

        var onStepCapturedListener: ((stepIndex: Int, text: String, isFinalHalt: Boolean) -> Unit)? = null

        fun startLearningMode(offerId: Long) {
            isLearnMode = true
            learningOfferId = offerId
            capturedPrompts.clear()
        }

        fun stopLearningMode() {
            isLearnMode = false
            learningOfferId = null
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = BingwaRepository(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val rootNode = rootInActiveWindow ?: return
        val dialogText = StringBuilder()
        traverseNode(rootNode, dialogText)

        val fullText = dialogText.toString().trim()
        if (fullText.isBlank()) return

        // Check if USSD dialog is showing
        val isUssdWindow = fullText.contains("bundle", ignoreCase = true) ||
                fullText.contains("safaricom", ignoreCase = true) ||
                fullText.contains("airtel", ignoreCase = true) ||
                fullText.contains("confirmed", ignoreCase = true) ||
                fullText.contains("select", ignoreCase = true) ||
                fullText.contains("enter", ignoreCase = true) ||
                fullText.contains("m-pesa", ignoreCase = true)

        if (!isUssdWindow) return

        // 1. LEARN MODE: Capture menu paths and HALT before final confirmation
        if (isLearnMode) {
            val isFinalConfirmationPrompt = fullText.contains("confirm", ignoreCase = true) ||
                    fullText.contains("deduct", ignoreCase = true) ||
                    fullText.contains("airtime", ignoreCase = true) ||
                    fullText.contains("pay with", ignoreCase = true) ||
                    fullText.contains("cost ksh", ignoreCase = true)

            val stepIndex = capturedPrompts.size + 1
            capturedPrompts.add(fullText)

            if (isFinalConfirmationPrompt) {
                // SAFETY HALT: Stop execution immediately to prevent accidental charges!
                scope.launch {
                    repository.log(
                        level = "WARNING",
                        tag = "USSD_LEARN_HALT",
                        message = "Accessibility Service HALTED USSD execution before final airtime deduction step.",
                        details = "Halted prompt: ${fullText.take(120)}"
                    )
                }
                onStepCapturedListener?.invoke(stepIndex, fullText, true)

                // Broadcast safe completion to UI
                val intent = Intent("com.example.bingwachapchap.USSD_LEARN_HALT").apply {
                    putExtra("HALTED_PROMPT", fullText)
                    putExtra("STEP_INDEX", stepIndex)
                    setPackage(packageName)
                }
                sendBroadcast(intent)
                return
            } else {
                // Intermediate step captured
                onStepCapturedListener?.invoke(stepIndex, fullText, false)
            }
        }

        // 2. NORMAL EXECUTION MODE: Log and broadcast response
        scope.launch {
            repository.log(
                level = "INFO",
                tag = "USSD_ENGINE",
                message = "Captured carrier dialog text",
                details = fullText.take(200)
            )
        }

        val intent = Intent("com.example.bingwachapchap.USSD_RESPONSE_RECEIVED").apply {
            putExtra("CARRIER_TEXT", fullText)
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun traverseNode(node: AccessibilityNodeInfo?, builder: StringBuilder) {
        if (node == null) return

        if (!node.text.isNullOrBlank()) {
            builder.append(node.text).append("\n")
        }

        for (i in 0 until node.childCount) {
            traverseNode(node.getChild(i), builder)
        }
    }

    override fun onInterrupt() {
        isLearnMode = false
    }
}
