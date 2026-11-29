package com.projectx.pa.contacts

/** One phone number of one person in the phone's contacts. @param kind for example "Mobile". */
data class Contact(val name: String, val number: String, val kind: String?)

/** The words of a name in small letters, without punctuation. */
private fun words(name: String): List<String> = name.lowercase()
    .split(Regex("""[^\p{L}\p{M}\p{N}]+"""))
    .filter { it.isNotEmpty() }

/** The same line however it is written: the last ten digits, or all of them if there are fewer. */
private fun line(number: String): String = number.filter { it.isDigit() }.takeLast(10)

/**
 * Who a spoken or typed name may mean. People named exactly that come first; failing that, everyone
 * with all those words in their name; failing that, with words starting that way. Nobody is guessed:
 * if several are left, all are returned and the user picks (FR-17).
 */
fun matchContacts(wanted: String, all: List<Contact>): List<Contact> {
    val asked = words(wanted)
    if (asked.isEmpty()) return emptyList()
    val found = all.filter { words(it.name) == asked }
        .ifEmpty { all.filter { contact -> words(contact.name).containsAll(asked) } }
        .ifEmpty {
            all.filter { contact -> asked.all { part -> words(contact.name).any { it.startsWith(part) } } }
        }
    return found.distinctBy { line(it.number) }
}

/** The last two digits, read back so the right number is confirmed (D-034). */
fun numberEnding(number: String): String = number.filter { it.isDigit() }.takeLast(2)
