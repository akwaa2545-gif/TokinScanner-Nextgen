package com.sungsan.thaiscannerv1

import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties

internal data class DbConfig(
    val host: String, val production: String, val warehouse: String,
    val username: String, val password: String,
) {
    init {
        require(listOf(host, production, warehouse, username, password).all {
            it.isNotBlank() && it.length <= 1024 && ';' !in it && '\u0000' !in it
        }) { "Database setup invalid" }
    }

    override fun toString() = "DbConfig(redacted)"

    fun connect(useWarehouse: Boolean, probe: Boolean = false): Connection {
        Class.forName("net.sourceforge.jtds.jdbc.Driver")
        val properties = Properties().apply {
            setProperty("user", username)
            setProperty("password", password)
            setProperty("databaseName", if (useWarehouse) warehouse else production)
            if (probe) {
                setProperty("loginTimeout", "8")
                setProperty("socketTimeout", "8")
            }
        }
        return DriverManager.getConnection("jdbc:jtds:sqlserver://$host:1433", properties)
    }
}

internal object DbAccess {
    // Only the original app can use the legacy local build settings.
    @Volatile var read: () -> DbConfig? = {
        if (BuildConfig.APPLICATION_ID == "com.sungsan.thaiscannerv1" && BuildConfig.DB_HOST.isNotBlank()) {
            DbConfig(BuildConfig.DB_HOST, BuildConfig.DB_PRODUCTION, BuildConfig.DB_WAREHOUSE,
                BuildConfig.DB_USER, BuildConfig.DB_PASSWORD)
        } else null
    }
}
