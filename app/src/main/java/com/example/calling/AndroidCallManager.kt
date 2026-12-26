package com.example.calling

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

/**
 * Safely wraps Android Telephony / Telecom calling APIs.
 *
 * Design guarantees:
 * - Never initiates a direct call without explicit user confirmation.
 * - Falls back cleanly to ACTION_DIAL when CALL_PHONE is denied or restricted.
 * - Never requests READ_CALL_LOG or silently requests Default Dialer role.
 * - Emergency calls ALWAYS use ACTION_DIAL so the user confirms & completes them in the system dialer.
 * - Never claims RINGING or ACTIVE without reliable InCallService evidence.
 */
object AndroidCallManager {

    fun hasCallPhonePermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

    fun isDefaultDialer(context: Context): Boolean = try {
        val tm = context.getSystemService(TelecomManager::class.java)
        tm?.defaultDialerPackage == context.packageName
    } catch (_: Exception) {
        false
    }

    /**
     * Reads the network/SIM country ISO honestly without fabricating defaults.
     */
    fun detectCountryIso(context: Context): String? = try {
        val tm = context.getSystemService(TelephonyManager::class.java)
        val networkIso = tm?.networkCountryIso?.trim().orEmpty()
        val simIso = tm?.simCountryIso?.trim().orEmpty()
        when {
            networkIso.length == 2 -> networkIso.uppercase()
            simIso.length == 2 -> simIso.uppercase()
            else -> null
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Queries available SIM / PhoneAccount options when permitted by the OS.
     * Returns an empty list safely on Wi-Fi-only tablets, emulators, or when permissions restrict access.
     */
    @SuppressLint("MissingPermission")
    fun getAvailableSimOptions(context: Context): List<SimSlotOption> {
        val results = mutableListOf<SimSlotOption>()
        try {
            val telecom = context.getSystemService(TelecomManager::class.java)
            val handles = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && hasReadPhoneState(context)) {
                telecom?.callCapablePhoneAccounts.orEmpty()
            } else {
                emptyList()
            }

            if (handles.isNotEmpty()) {
                val subMgr = context.getSystemService(SubscriptionManager::class.java)
                val activeSubs = try {
                    if (hasReadPhoneState(context)) subMgr?.activeSubscriptionInfoList.orEmpty() else emptyList()
                } catch (_: Exception) {
                    emptyList()
                }

                handles.forEachIndexed { idx, handle ->
                    val acct = try {
                        telecom?.getPhoneAccount(handle)
                    } catch (_: Exception) {
                        null
                    }
                    val subLabel = activeSubs.getOrNull(idx)?.let { sub ->
                        val carrier = sub.carrierName?.toString().orEmpty().trim()
                        val slot = sub.simSlotIndex + 1
                        if (carrier.isNotEmpty()) "SIM $slot ($carrier)" else "SIM $slot"
                    }
                    val label = subLabel
                        ?: acct?.label?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                        ?: "SIM ${idx + 1}"
                    results.add(SimSlotOption(id = "sim_$idx", label = label, handle = handle))
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return results
    }

    private fun hasReadPhoneState(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Initiates a user-confirmed phone call using ACTION_CALL when permitted, otherwise
     * safely falling back to ACTION_DIAL.
     */
    fun initiateConfirmedCall(
        context: Context,
        rawPhoneNumber: String,
        simOption: SimSlotOption? = null,
        preferDirectCall: Boolean = true
    ): CallLaunchResult {
        val sanitized = CallCommandUtils.sanitizePhoneNumber(rawPhoneNumber)
        if (!CallCommandUtils.isValidPhoneNumber(sanitized)) {
            return CallLaunchResult(
                launched = false,
                method = CallLaunchMethod.ACTION_DIAL,
                resultingState = CallEngineState.FAILED,
                message = "Invalid phone number: \"$rawPhoneNumber\"."
            )
        }

        val telUri = Uri.parse("tel:$sanitized")
        val canDirectCall = preferDirectCall && hasCallPhonePermission(context)
        val method = if (canDirectCall) CallLaunchMethod.ACTION_CALL else CallLaunchMethod.ACTION_DIAL
        val action = if (canDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL

        val intent = Intent(action, telUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (simOption?.handle != null) {
                putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simOption.handle)
            }
        }

        return try {
            context.startActivity(intent)
            val msg = if (canDirectCall) {
                "Call handed off to Android Telephony ($sanitized)."
            } else {
                "Opened system dialer with $sanitized. Tap Call to connect."
            }
            CallLaunchResult(
                launched = true,
                method = method,
                resultingState = CallEngineState.DIALING,
                message = msg
            )
        } catch (se: SecurityException) {
            // Safe fallback to ACTION_DIAL if system refused ACTION_CALL
            if (canDirectCall) {
                openDialerFallback(context, telUri, sanitized, simOption)
            } else {
                CallLaunchResult(
                    launched = false,
                    method = method,
                    resultingState = CallEngineState.FAILED,
                    message = se.localizedMessage ?: "Calling permission denied by Android."
                )
            }
        } catch (e: Exception) {
            CallLaunchResult(
                launched = false,
                method = method,
                resultingState = CallEngineState.FAILED,
                message = e.localizedMessage ?: "No phone dialer app available on this device."
            )
        }
    }

    private fun openDialerFallback(
        context: Context,
        telUri: Uri,
        sanitized: String,
        simOption: SimSlotOption?
    ): CallLaunchResult {
        val dialIntent = Intent(Intent.ACTION_DIAL, telUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (simOption?.handle != null) {
                putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simOption.handle)
            }
        }
        return try {
            context.startActivity(dialIntent)
            CallLaunchResult(
                launched = true,
                method = CallLaunchMethod.ACTION_DIAL,
                resultingState = CallEngineState.DIALING,
                message = "Direct call unavailable; opened system dialer with $sanitized."
            )
        } catch (e: Exception) {
            CallLaunchResult(
                launched = false,
                method = CallLaunchMethod.ACTION_DIAL,
                resultingState = CallEngineState.FAILED,
                message = e.localizedMessage ?: "Unable to open system dialer."
            )
        }
    }

    /**
     * Always opens Android's system dialer for emergency calling (NEVER auto-dials via ACTION_CALL).
     */
    fun openEmergencyDialer(context: Context, emergencyNumber: String?): CallLaunchResult {
        val valid = emergencyNumber?.takeIf { CallCommandUtils.isValidEmergencyNumber(it) }
        val intent = if (valid != null) {
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$valid"))
        } else {
            Intent(Intent.ACTION_DIAL)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            CallLaunchResult(
                launched = true,
                method = CallLaunchMethod.EMERGENCY_DIALER,
                resultingState = CallEngineState.DIALING,
                message = if (valid != null) {
                    "Opened system dialer with emergency number $valid. Confirm & call if this is an emergency."
                } else {
                    "Opened system dialer. Enter your local emergency number to call."
                }
            )
        } catch (e: Exception) {
            CallLaunchResult(
                launched = false,
                method = CallLaunchMethod.EMERGENCY_DIALER,
                resultingState = CallEngineState.FAILED,
                message = e.localizedMessage ?: "Unable to open system emergency dialer."
            )
        }
    }
}
