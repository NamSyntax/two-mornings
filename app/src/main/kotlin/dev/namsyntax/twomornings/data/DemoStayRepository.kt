package dev.namsyntax.twomornings.data

import dev.namsyntax.twomornings.model.ArrivalPlan
import dev.namsyntax.twomornings.model.Stay
import dev.namsyntax.twomornings.model.StayType

object DemoStayRepository : StayRepository {
    override fun getStays(): List<Stay> = listOf(
        Stay(
            id = "pine",
            name = "Pine Veranda",
            type = StayType.HOMESTAY,
            area = "Pine Hill, Da Lat",
            setting = "Pine forest",
            description = "Wake up above the pines in a private double room with an en suite bathroom " +
                "and a balcony just for two. The hosts live downstairs.",
            arrival = ArrivalPlan(
                luggageFrom = 6,
                checkInFrom = 14,
                access = "Cars stop at the foot of the hill. Walk 150 m uphill to the house.",
            ),
            firstNight = 780_000L,
            secondNight = 820_000L,
            serviceFee = 80_000L,
        ),
        Stay(
            id = "market",
            name = "Market House",
            type = StayType.HOTEL,
            area = "Central Market, Da Lat",
            setting = "City view",
            description = "This sunny double room in a small boutique hotel overlooks the market. " +
                "It has a private bathroom. You may hear traffic as the stalls open.",
            arrival = ArrivalPlan(
                luggageFrom = 8,
                checkInFrom = 13,
                access = "Taxis can pull up to the lobby. A lift serves every floor.",
            ),
            firstNight = 720_000L,
            secondNight = 760_000L,
            serviceFee = 0L,
        ),
        Stay(
            id = "garden",
            name = "Fern Cottage",
            type = StayType.ENTIRE_HOME,
            area = "Cam Ly, Da Lat",
            setting = "Garden view",
            description = "Have the whole cottage to yourselves. Make coffee in the kitchenette " +
                "and take it out to the little table among the ferns.",
            arrival = ArrivalPlan(
                luggageFrom = 7,
                checkInFrom = 14,
                access = "From the garden gate, follow the flat stone path for 40 m.",
            ),
            firstNight = 900_000L,
            secondNight = 960_000L,
            serviceFee = 100_000L,
        ),
    )
}
