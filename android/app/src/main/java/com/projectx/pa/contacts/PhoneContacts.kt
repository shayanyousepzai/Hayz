package com.projectx.pa.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Phone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Looks people up in the phone's contacts. The contacts are read on the phone, kept nowhere and
 * never sent anywhere (docs/03-AI-AND-MEMORY.md §3).
 */
class PhoneContacts(private val context: Context) {

    suspend fun find(name: String): Lookup {
        val allowed = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) return Lookup.NoPermission
        return withContext(Dispatchers.IO) { Lookup.Found(matchContacts(name, readAll())) }
    }

    // Contacts that cannot be read count as none found.
    private fun readAll(): List<Contact> = try {
        val columns = arrayOf(Phone.DISPLAY_NAME_PRIMARY, Phone.NUMBER, Phone.TYPE, Phone.LABEL)
        context.contentResolver.query(Phone.CONTENT_URI, columns, null, null, null)?.use { rows ->
            val found = mutableListOf<Contact>()
            while (rows.moveToNext()) {
                val person = rows.getString(0)
                val number = rows.getString(1)
                if (person != null && number != null) {
                    val kind = Phone.getTypeLabel(context.resources, rows.getInt(2), rows.getString(3))
                    found += Contact(person, number, kind?.toString())
                }
            }
            found
        }.orEmpty()
    } catch (_: RuntimeException) {
        emptyList()
    }
}
