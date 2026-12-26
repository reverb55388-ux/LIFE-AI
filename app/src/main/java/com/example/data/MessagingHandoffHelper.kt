package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

enum class MessagingApp(val label: String, val packageNames: List<String>) {
    WHATSAPP("WhatsApp", listOf("com.whatsapp", "com.whatsapp.w4b")),
    MESSENGER("Messenger", listOf("com.facebook.orca")),
    IMO("IMO", listOf("com.imo.android.imoim"))
}

data class MessageDraft(
    val app: MessagingApp,
    val recipientName: String,
    val phoneNumber: String = "",
    val messageBody: String,
    val candidates: List<ContactCandidate> = emptyList()
)

data class HandoffResult(
    val launched: Boolean,
    val userNotice: String
)

object MessagingHandoffHelper {

    fun isAppInstalled(context: Context, app: MessagingApp): Boolean {
        return findInstalledPackage(context, app) != null
    }

    private fun findInstalledPackage(context: Context, app: MessagingApp): String? {
        val pm = context.packageManager
        for (pkg in app.packageNames) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                return pkg
            } catch (_: Exception) {
            }
        }
        return null
    }

    /**
     * Hands off a user-confirmed draft to WhatsApp, Messenger, or IMO (or Android Share Sheet fallback).
     * Never silently sends messages in background — the user always reviews and taps Send inside the target app.
     */
    fun launchHandoff(context: Context, draft: MessageDraft): HandoffResult {
        val body = draft.messageBody.trim()
        val installedPkg = findInstalledPackage(context, draft.app)

        if (draft.app == MessagingApp.WHATSAPP) {
            val digits = draft.phoneNumber.replace(Regex("[^0-9]"), "")
            if (digits.isNotEmpty()) {
                val url = "https://wa.me/$digits?text=${Uri.encode(body)}"
                val uriIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    if (installedPkg != null) setPackage(installedPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (tryStartActivity(context, uriIntent)) {
                    return HandoffResult(
                        launched = true,
                        userNotice = "Opened WhatsApp draft for ${draft.recipientName.ifBlank { digits }}. Review and tap Send."
                    )
                }
            }
        }

        if (installedPkg != null) {
            val targeted = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
                setPackage(installedPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, targeted)) {
                return HandoffResult(
                    launched = true,
                    userNotice = "Opened ${draft.app.label} with your draft. Pick ${draft.recipientName.ifBlank { "recipient" }} and tap Send."
                )
            }
        }

        val chooser = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, body)
            },
            "Send via ${draft.app.label}"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = tryStartActivity(context, chooser)
        return HandoffResult(
            launched = ok,
            userNotice = if (ok) {
                "${draft.app.label} is not installed; opened Android Share Sheet so you can choose an app and tap Send."
            } else {
                "Could not open messaging handoff on this device."
            }
        )
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
