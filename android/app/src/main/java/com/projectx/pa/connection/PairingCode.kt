package com.projectx.pa.connection

// The code the computer shows, for example ABCD-EFGH. The app keeps the 8 characters and the Setup
// screen draws the dash; the server accepts the code with or without it.

const val PAIRING_CODE_LENGTH = 8

fun cleanCode(input: String): String =
    input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(PAIRING_CODE_LENGTH)
