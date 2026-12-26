package com.example.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.calling.CallCommandUtils
import com.example.calling.RichContactCandidate

data class ContactCandidate(
    val displayName: String,
    val phoneNumber: String
)

object ContactsHelper {
    fun hasContactsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * Backward-compatible name lookup used by Smart Messaging handoff.
     * Strictly local; never uploads contacts.
     */
    fun findContactsByName(context: Context, query: String, limit: Int = 5): List<ContactCandidate> =
        searchContactsLocal(context, query, limit).map {
            ContactCandidate(displayName = it.displayName, phoneNumber = it.phoneNumber)
        }

    /**
     * Local-only contacts search supporting:
     * - Name search with Bengali/English/Arabic relationship alias expansion
     * - Direct phone number search (normalized digits)
     * - Duplicate contact names (distinguished by contactId + phoneNumber)
     * - Multiple phone numbers per contact (with type labels like Mobile / Home / Work)
     * - Local thumbnail photo URI (never uploaded)
     */
    fun searchContactsLocal(
        context: Context,
        query: String,
        limit: Int = 12
    ): List<RichContactCandidate> {
        val clean = query.trim()
        if (clean.isEmpty() || !hasContactsPermission(context)) return emptyList()

        val searchTerms = CallCommandUtils.resolveRelationshipAlias(clean)
        val digitQuery = CallCommandUtils.sanitizePhoneNumber(clean).removePrefix("+")
        val isPhoneQuery = digitQuery.length >= 3 && digitQuery.all { it.isDigit() }

        val results = mutableListOf<RichContactCandidate>()
        val seen = mutableSetOf<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
            ContactsContract.CommonDataKinds.Phone.LABEL,
            ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
        )

        val whereClauses = mutableListOf<String>()
        val args = mutableListOf<String>()

        searchTerms.forEach { term ->
            whereClauses.add("${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?")
            args.add("%$term%")
        }
        if (isPhoneQuery) {
            whereClauses.add("${ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER} LIKE ?")
            args.add("%$digitQuery%")
            whereClauses.add("${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?")
            args.add("%$digitQuery%")
        }

        val selection = whereClauses.joinToString(" OR ")
        val selectionArgs = args.toTypedArray()
        val sortOrder = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"

        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
                val labelIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.LABEL)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)

                while (cursor.moveToNext() && results.size < limit) {
                    val contactId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
                    val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    val normalized = CallCommandUtils.sanitizePhoneNumber(rawNumber)
                    val typeInt = if (typeIdx >= 0) cursor.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
                    val customLabel = if (labelIdx >= 0) cursor.getString(labelIdx) else null
                    val typeLabel = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources,
                        typeInt,
                        customLabel
                    )?.toString().orEmpty().ifBlank { "Phone" }
                    val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null

                    val dedupKey = "$contactId|$name|$normalized"
                    if (name.isNotBlank() && normalized.isNotBlank() && seen.add(dedupKey)) {
                        results.add(
                            RichContactCandidate(
                                contactId = contactId,
                                displayName = name,
                                phoneNumber = normalized,
                                numberTypeLabel = typeLabel,
                                photoUri = photoUri
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        return results
    }
}
