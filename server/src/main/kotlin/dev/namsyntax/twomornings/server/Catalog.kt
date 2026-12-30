package dev.namsyntax.twomornings.server

import dev.namsyntax.twomornings.booking.*
import java.sql.Connection
import java.sql.ResultSet
import java.time.LocalDate
import javax.sql.DataSource

internal val demoOwners = mapOf(
    "pine" to "demo-host",
    "market" to "demo-host",
    "garden" to "demo-host-2",
)

internal fun DataSource.initialize(provider: String, owners: Map<String, String>, today: LocalDate) {
    transaction {
        // Serialize startup DDL and seeding when several server replicas start together.
        query("SELECT pg_advisory_xact_lock(384171)") { Unit }
        val schema = checkNotNull(javaClass.getResourceAsStream("/schema.sql"))
            .bufferedReader().use { it.readText() }
        createStatement().use { it.execute(schema) }
        execute(
            "INSERT INTO service_config VALUES (true, ?, ?) ON CONFLICT DO NOTHING",
            provider, today,
        )
        check(query("SELECT identity_provider FROM service_config") { it.getString(1) }.single() == provider) {
            "This database belongs to a different identity provider. Choose a separate database."
        }
        for (stay in properties) {
            execute(
                """INSERT INTO properties (id, owner_uid) VALUES (?, ?)
                   ON CONFLICT (id) DO UPDATE SET owner_uid = EXCLUDED.owner_uid""",
                stay.id, owners.getValue(stay.id),
            )
            execute(
                """INSERT INTO unit_types (id, property_id, rooms, capacity, fee)
                   VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""",
                stay.id, stay.id, stay.rooms, stay.capacity, stay.fee,
            )
            val matches = query(
                "SELECT 1 FROM unit_types WHERE id = ? AND rooms = ? AND capacity = ? AND fee = ?",
                stay.id, stay.rooms, stay.capacity, stay.fee,
            ) { true }
            check(matches.isNotEmpty()) { "Migrate the unit types before changing the catalog." }
        }
        extendCalendar(today)
    }
}

internal fun Connection.extendCalendar(today: LocalDate) {
    val until = today.plusDays(180)
    val first = query("SELECT seeded_until FROM service_config FOR UPDATE") {
        it.getObject(1, LocalDate::class.java)
    }.single().coerceAtLeast(today)
    if (first >= until) return
    prepareStatement(
        """INSERT INTO inventory_nights
           (unit_id, night, rate, sellable, remaining, luggage_from, check_in_from, updated)
           VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING""",
    ).use { batch ->
        for (stay in properties) {
            var date = first
            while (date < until) {
                val night = defaultNight(stay.id, date)
                batch.setString(1, stay.id)
                batch.setObject(2, date)
                batch.setLong(3, night.rate)
                batch.setInt(4, stay.rooms)
                batch.setInt(5, night.remaining)
                batch.setInt(6, night.luggageFrom)
                batch.setInt(7, night.checkInFrom)
                batch.setObject(8, today)
                batch.addBatch()
                date = date.plusDays(1)
            }
        }
        batch.executeBatch()
    }
    execute("UPDATE service_config SET seeded_until = ?", until)
}

internal fun readNight(row: ResultSet) = Night(
    stayId = row.getString("unit_id"),
    date = row.getString("night"),
    rate = row.getLong("rate"),
    remaining = row.getInt("remaining"),
    blocked = row.getBoolean("blocked"),
    luggageFrom = row.getInt("luggage_from"),
    checkInFrom = row.getInt("check_in_from"),
    updated = row.getString("updated"),
)

internal fun Connection.lockNights(stayId: String, plan: SearchPlan): List<Night> = query(
    """SELECT * FROM inventory_nights WHERE unit_id = ? AND night >= ? AND night < ?
       ORDER BY night FOR UPDATE""",
    stayId, LocalDate.parse(plan.checkIn), LocalDate.parse(plan.checkOut),
    read = ::readNight,
)

internal fun Connection.owner(stayId: String): String = query(
    "SELECT owner_uid FROM properties WHERE id = ? FOR SHARE", stayId,
) { it.getString(1) }.singleOrNull() ?: missing()
