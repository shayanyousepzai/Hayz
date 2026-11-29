package com.projectx.pa.contacts

/** What looking someone up on the phone gave. */
sealed interface Lookup {
    /** P.A. may not read the contacts. */
    data object NoPermission : Lookup

    /** Everyone the name may mean; empty if nobody. */
    data class Found(val contacts: List<Contact>) : Lookup
}
