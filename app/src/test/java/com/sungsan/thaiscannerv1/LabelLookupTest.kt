package com.sungsan.thaiscannerv1

import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelLookupTest {
    @Test
    fun lotNumberIsBoundAsDataAndMatchingRowIsReturned() {
        val lot = "DEMO'001"
        var rowRead = false
        var binding: List<Any?>? = null
        val row = mapOf(
            "MFG_LOTNO" to lot,
            "MFG_PARTNO" to "DEMO-PART",
            "ENDUSR_PARTNO" to "CUSTOMER-PART",
            "ENDUSR_LOTNO" to "CUSTOMER-LOT",
            "TOTAL_QTY" to "25",
        )
        val resultSet = jdbcProxy(ResultSet::class.java) { method, args ->
            when (method) {
                "next" -> (!rowRead).also { rowRead = true }
                "getString" -> row.getValue(args.single() as String)
                "close" -> null
                else -> error("Unexpected result method: $method")
            }
        }
        val statement = jdbcProxy(PreparedStatement::class.java) { method, args ->
            when (method) {
                "setString" -> { binding = args; null }
                "executeQuery" -> {
                    assertEquals(listOf(1, lot), binding)
                    resultSet
                }
                "close" -> null
                else -> error("Unexpected statement method: $method")
            }
        }
        val connection = jdbcProxy(Connection::class.java) { method, args ->
            assertEquals("prepareStatement", method)
            assertEquals("SELECT * FROM TBL_LABEL_DATA WHERE MFG_LOTNO = ?", args.single())
            statement
        }

        val result = SQLServer().getLabelData(connection, lot).single()

        assertEquals(lot, result.MfgLotNo)
        assertEquals("CUSTOMER-LOT", result.CustLotNo)
        assertEquals(25, result.Qty)
    }

    private fun <T : Any> jdbcProxy(type: Class<T>, invoke: (String, List<Any?>) -> Any?): T {
        val proxy = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            invoke(method.name, args?.toList().orEmpty())
        }
        return checkNotNull(type.cast(proxy))
    }
}
