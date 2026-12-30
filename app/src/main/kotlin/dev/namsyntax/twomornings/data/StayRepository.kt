package dev.namsyntax.twomornings.data

import dev.namsyntax.twomornings.model.Stay

fun interface StayRepository {
    fun getStays(): List<Stay>
}
