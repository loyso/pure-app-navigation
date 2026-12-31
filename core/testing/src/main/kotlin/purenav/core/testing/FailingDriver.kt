package purenav.core.testing

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement

class FailingDriver(private val driver: SQLiteDriver) : SQLiteDriver by driver {
    @Volatile
    private var failing: List<String> = emptyList()

    @Volatile
    private var failure: Exception? = null

    fun fail(failure: Exception, vararg statements: String = arrayOf("")) {
        failing = statements.toList()
        this.failure = failure
    }

    fun work() {
        failure = null
    }

    override fun open(fileName: String): SQLiteConnection = Connection(driver.open(fileName))

    private fun failIfAsked(sql: String) {
        failure?.let { if (failing.any(sql::contains)) throw it }
    }

    private inner class Connection(private val connection: SQLiteConnection) : SQLiteConnection by connection {
        override fun prepare(sql: String): SQLiteStatement = Statement(sql, connection.prepare(sql))
    }

    private inner class Statement(private val sql: String, private val statement: SQLiteStatement) : SQLiteStatement by statement {
        override fun step(): Boolean {
            failIfAsked(sql)
            return statement.step()
        }
    }
}
