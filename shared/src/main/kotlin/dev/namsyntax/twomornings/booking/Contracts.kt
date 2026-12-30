package dev.namsyntax.twomornings.booking

import kotlinx.serialization.Serializable

@Serializable
data class Account(val id: String, val properties: List<String> = emptyList())

@Serializable
data class ErrorBody(val message: String)

@Serializable
data class Night(
    val stayId: String,
    val date: String,
    val rate: Long,
    val remaining: Int,
    val blocked: Boolean = false,
    val luggageFrom: Int,
    val checkInFrom: Int,
    val updated: String,
)

@Serializable
data class NightEdit(
    val stayId: String,
    val date: String,
    val rate: Long,
    val blocked: Boolean,
    val luggageFrom: Int,
    val checkInFrom: Int,
)

@Serializable
enum class Preference { ANY, FOREST, EARLY_BAGS }

@Serializable
data class SearchPlan(
    val checkIn: String,
    val checkOut: String,
    val guests: Int = 2,
    val rooms: Int = 1,
    val budget: Long = 0,
    val preference: Preference = Preference.ANY,
)

@Serializable
data class Offer(
    val stayId: String,
    val plan: SearchPlan,
    val nights: List<Night>,
    val fee: Long,
    val total: Long,
)

@Serializable
data class QuoteInput(val stayId: String, val plan: SearchPlan, val arrivalHour: Int)

@Serializable
data class Quote(
    val id: String,
    val offer: Offer,
    val arrivalHour: Int,
    val expiresAt: Long,
    val cancelBefore: Long = cutoff(offer.plan.checkIn, 0),
    val taxesIncluded: Boolean = true,
    val payAtProperty: Boolean = true,
)

@Serializable
data class RequestInput(val quoteId: String, val key: String)

@Serializable
enum class Status { PENDING, CONFIRMED, REJECTED, WITHDRAWN, CANCELLED, EXPIRED, COMPLETED }

@Serializable
data class ReviewInput(val stars: Int, val luggageMatched: Boolean, val comment: String = "")

@Serializable
data class Trip(
    val id: String,
    val guestId: String,
    val offer: Offer,
    val arrivalHour: Int,
    val status: Status,
    val createdAt: Long,
    val deadline: Long,
    val review: ReviewInput? = null,
)
