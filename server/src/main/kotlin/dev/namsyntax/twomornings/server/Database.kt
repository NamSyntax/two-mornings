package dev.namsyntax.twomornings.server

import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import javax.sql.DataSource

internal fun <T> DataSource.transaction(block: Connection.() -> T): T = connection.use { connection ->
    connection.autoCommit = false
    try {
        val result = connection.block()
        connection.commit()
        result
    } catch (failure: Throwable) {
        try {
            connection.rollback()
        } catch (rollback: Throwable) {
            failure.addSuppressed(rollback)
        }
        throw failure
    }
}

private fun Connection.statement(sql: String, args: Array<out Any?>): PreparedStatement =
    prepareStatement(sql).apply {
        args.forEachIndexed { index, value -> setObject(index + 1, value) }
    }

internal fun Connection.execute(sql: String, vararg args: Any?): Int =
    statement(sql, args).use { it.executeUpdate() }

internal fun <T> Connection.query(
    sql: String,
    vararg args: Any?,
    read: (ResultSet) -> T,
): List<T> = statement(sql, args).use { statement ->
    statement.executeQuery().use { result ->
        buildList {
            while (result.next()) add(read(result))
        }
    }
}
