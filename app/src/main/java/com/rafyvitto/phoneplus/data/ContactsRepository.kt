package com.rafyvitto.phoneplus.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Locale

class ContactsRepository(private val context: Context) {

    private val resolver = context.contentResolver
    private val lookupCache = LruCache<String, Optional>(256)

    /** Wrapper so negative lookups can be cached too. */
    private class Optional(val value: ContactMatch?)

    fun contacts(sortByLastName: Boolean): Flow<List<Contact>> =
        resolver.observeQuery(ContactsContract.Contacts.CONTENT_URI, emptyList()) {
            lookupCache.evictAll()
            queryContacts(sortByLastName)
        }

    private fun queryContacts(sortByLastName: Boolean): List<Contact> {
        val numbersByContact = HashMap<Long, MutableList<PhoneEntry>>()
        resolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.CONTACT_ID, Phone.NUMBER, Phone.NORMALIZED_NUMBER, Phone.TYPE, Phone.LABEL, Phone.IS_SUPER_PRIMARY),
            null,
            null,
            null,
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(Phone.CONTACT_ID)
            val iNum = c.getColumnIndexOrThrow(Phone.NUMBER)
            val iNorm = c.getColumnIndexOrThrow(Phone.NORMALIZED_NUMBER)
            val iType = c.getColumnIndexOrThrow(Phone.TYPE)
            val iLabel = c.getColumnIndexOrThrow(Phone.LABEL)
            val iPrimary = c.getColumnIndexOrThrow(Phone.IS_SUPER_PRIMARY)
            while (c.moveToNext()) {
                val number = c.getString(iNum) ?: continue
                val normalized = c.getString(iNorm) ?: PhoneNumbers.normalize(context, number)
                val list = numbersByContact.getOrPut(c.getLong(iId)) { mutableListOf() }
                if (list.none { it.normalized == normalized && normalized.isNotEmpty() }) {
                    list += PhoneEntry(
                        number = number,
                        normalized = normalized,
                        typeLabel = Phone.getTypeLabel(context.resources, c.getInt(iType), c.getString(iLabel)).toString(),
                        isPrimary = c.getInt(iPrimary) != 0,
                    )
                }
            }
        }

        val nameColumn = if (sortByLastName) {
            ContactsContract.Contacts.DISPLAY_NAME_ALTERNATIVE
        } else {
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY
        }
        val sortColumn = if (sortByLastName) {
            ContactsContract.Contacts.SORT_KEY_ALTERNATIVE
        } else {
            ContactsContract.Contacts.SORT_KEY_PRIMARY
        }
        val result = ArrayList<Contact>()
        resolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.LOOKUP_KEY,
                nameColumn,
                sortColumn,
                ContactsContract.Contacts.PHOTO_URI,
                ContactsContract.Contacts.PHOTO_THUMBNAIL_URI,
                ContactsContract.Contacts.STARRED,
            ),
            null,
            null,
            "$sortColumn COLLATE LOCALIZED ASC",
        )?.use { c ->
            val iId = c.getColumnIndexOrThrow(ContactsContract.Contacts._ID)
            val iLookup = c.getColumnIndexOrThrow(ContactsContract.Contacts.LOOKUP_KEY)
            val iName = c.getColumnIndexOrThrow(nameColumn)
            val iSort = c.getColumnIndexOrThrow(sortColumn)
            val iPhoto = c.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_URI)
            val iThumb = c.getColumnIndexOrThrow(ContactsContract.Contacts.PHOTO_THUMBNAIL_URI)
            val iStar = c.getColumnIndexOrThrow(ContactsContract.Contacts.STARRED)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val name = c.getString(iName)?.takeIf { it.isNotBlank() } ?: continue
                result += Contact(
                    id = id,
                    lookupKey = c.getString(iLookup) ?: "",
                    name = name,
                    photoUri = c.getString(iPhoto),
                    thumbnailUri = c.getString(iThumb),
                    starred = c.getInt(iStar) != 0,
                    numbers = numbersByContact[id].orEmpty(),
                    sortKey = (c.getString(iSort) ?: name).uppercase(Locale.getDefault()),
                )
            }
        }
        return result
    }

    suspend fun setStarred(contactId: Long, starred: Boolean) = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply { put(ContactsContract.Contacts.STARRED, if (starred) 1 else 0) }
            resolver.update(
                ContactsContract.Contacts.CONTENT_URI,
                values,
                "${ContactsContract.Contacts._ID} = ?",
                arrayOf(contactId.toString()),
            )
        }
    }

    /** Reverse lookup (cached) of a phone number to a contact. Safe to call from the main thread via IO. */
    suspend fun lookup(number: String?): ContactMatch? = withContext(Dispatchers.IO) { lookupBlocking(number) }

    fun lookupBlocking(number: String?): ContactMatch? {
        if (number.isNullOrBlank()) return null
        lookupCache.get(number)?.let { return it.value }
        val match = runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            resolver.query(
                uri,
                arrayOf(
                    ContactsContract.PhoneLookup.CONTACT_ID,
                    ContactsContract.PhoneLookup.LOOKUP_KEY,
                    ContactsContract.PhoneLookup.DISPLAY_NAME,
                    ContactsContract.PhoneLookup.PHOTO_URI,
                    ContactsContract.PhoneLookup.TYPE,
                    ContactsContract.PhoneLookup.LABEL,
                ),
                null,
                null,
                null,
            )?.use { c ->
                if (!c.moveToFirst()) return@use null
                val contactId = c.getLong(0)
                val lookupKey = c.getString(1)
                val name = c.getString(2) ?: return@use null
                val rawPhotoUri = c.getString(3)
                val bestPhotoUri = CallerPhotoLoader.resolveBestLocalPhotoUri(
                    context = context,
                    contactId = contactId,
                    lookupKey = lookupKey,
                    fallbackUri = rawPhotoUri,
                )?.toString() ?: rawPhotoUri
                ContactMatch(
                    contactId = contactId,
                    lookupKey = lookupKey,
                    name = name,
                    photoUri = bestPhotoUri,
                    label = Phone.getTypeLabel(context.resources, c.getInt(4), c.getString(5)).toString(),
                )
            }
        }.getOrNull()
        lookupCache.put(number, Optional(match))
        return match
    }

    /** Clears a cached lookup so incoming calls pick up newly synced high-resolution photos. */
    fun invalidateLookup(number: String?) {
        if (!number.isNullOrBlank()) lookupCache.remove(number)
    }
}
