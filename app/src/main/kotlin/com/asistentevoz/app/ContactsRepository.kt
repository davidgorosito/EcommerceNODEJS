package com.asistentevoz.app

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import com.asistentevoz.parser.ContactMatcher
import com.asistentevoz.parser.PhoneNumbers

/** Un contacto candidato. [value] es el número internacional (WhatsApp) o la dirección (email). */
data class ContactMatch(val name: String, val value: String, val detail: String, val score: Int)

/** Busca contactos de la agenda del teléfono por el nombre dicho. */
class ContactsRepository(private val context: Context) {

    private data class Candidate(val name: String, val value: String, val detail: String)

    fun findWhatsApp(query: String, countryCode: String): List<ContactMatch> =
        rank(query, whatsAppProfiles() + phoneNumbers(countryCode))

    fun findEmail(query: String): List<ContactMatch> {
        val candidates = query(Email.CONTENT_URI, arrayOf(Contacts.DISPLAY_NAME, Email.ADDRESS), null, null) { c ->
            val name = c.getString(0)
            val address = c.getString(1)
            if (name.isNullOrBlank() || address.isNullOrBlank()) null else Candidate(name, address, address)
        }
        return rank(query, candidates)
    }

    /** Contactos que WhatsApp sincronizó en la agenda: traen el número exacto que usa WhatsApp. */
    private fun whatsAppProfiles(): List<Candidate> =
        query(
            Data.CONTENT_URI,
            arrayOf(Contacts.DISPLAY_NAME, Data.DATA1),
            "${Data.MIMETYPE} IN (?, ?)",
            arrayOf(WHATSAPP_MIME, WHATSAPP_BUSINESS_MIME),
        ) { c ->
            val name = c.getString(0)
            val number = c.getString(1).orEmpty().substringBefore('@').filter(Char::isDigit)
            if (name.isNullOrBlank() || number.isEmpty()) null else Candidate(name, number, "+$number")
        }

    private fun phoneNumbers(countryCode: String): List<Candidate> =
        query(Phone.CONTENT_URI, arrayOf(Contacts.DISPLAY_NAME, Phone.NUMBER), null, null) { c ->
            val name = c.getString(0)
            val raw = c.getString(1).orEmpty()
            val international = PhoneNumbers.forWhatsApp(raw, countryCode)
            if (name.isNullOrBlank() || international == null) null else Candidate(name, international, raw)
        }

    private fun rank(query: String, candidates: List<Candidate>): List<ContactMatch> =
        ContactMatcher.rank(query, candidates, { it.name })
            .distinctBy { it.first.name }
            .take(MAX_RESULTS)
            .map { (c, score) -> ContactMatch(c.name, c.value, c.detail, score) }

    private inline fun <T> query(
        uri: Uri,
        projection: Array<String>,
        selection: String?,
        args: Array<String>?,
        map: (Cursor) -> T?,
    ): List<T> =
        context.contentResolver.query(uri, projection, selection, args, null)?.use { c ->
            buildList { while (c.moveToNext()) map(c)?.let(::add) }
        } ?: emptyList()

    private companion object {
        const val WHATSAPP_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.profile"
        const val WHATSAPP_BUSINESS_MIME = "vnd.android.cursor.item/vnd.com.whatsapp.w4b.profile"
        const val MAX_RESULTS = 6
    }
}
