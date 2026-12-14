package io.github.quezka.herald.infra.contacts

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Phone as P
import io.github.quezka.herald.domain.Contact
import io.github.quezka.herald.domain.ContactDirectory
import io.github.quezka.herald.domain.Phone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** needs `READ_CONTACTS` ; no perm -> empty list */
class AndroidContactDirectory(private val context: Context) : ContactDirectory {

    override suspend fun search(query: String): List<Contact> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext emptyList()
        val rows = mutableMapOf<Long, Pair<String, MutableList<Phone>>>()
        try {
            context.contentResolver.query(
                P.CONTENT_URI,
                arrayOf(P.CONTACT_ID, P.DISPLAY_NAME_PRIMARY, P.NUMBER, P.TYPE, P.LABEL),
                "${P.DISPLAY_NAME_PRIMARY} LIKE ?",
                arrayOf("%$q%"),
                "${P.DISPLAY_NAME_PRIMARY} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: continue
                    val number = c.getString(2) ?: continue
                    val label = P.getTypeLabel(context.resources, c.getInt(3), c.getString(4)).toString()
                    rows.getOrPut(id) { name to mutableListOf() }.second += Phone(number, label)
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }
        rows.map { (id, v) -> Contact(id, v.first, v.second) }
    }
}
