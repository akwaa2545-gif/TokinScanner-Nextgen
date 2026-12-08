package com.sungsan.thaiscannerv1

import android.os.StrictMode
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.SQLException

class SQLServer {
    private val host = BuildConfig.DB_HOST
    private val port = 1433
    private val dbName1 = BuildConfig.DB_PRODUCTION
    private val dbName2 = BuildConfig.DB_WAREHOUSE
    private val usrName = BuildConfig.DB_USER
    private val password = BuildConfig.DB_PASSWORD

    fun SQLProdConn(): Connection? {
        if (host.isBlank() || dbName1.isBlank() || usrName.isBlank() || password.isBlank()) return null

        var conn: Connection? = null
        var connStr: String? = null

        StrictMode.ThreadPolicy.Builder().permitAll().build().let {
            StrictMode.setThreadPolicy(it)
        }

        try {
            Class.forName("net.sourceforge.jtds.jdbc.Driver")
            connStr = "jdbc:jtds:sqlserver://${host}:${port};" +
                    "databaseName=${dbName1};user=${usrName};password=${password};"
            conn = DriverManager.getConnection(connStr)

        } catch (e: SQLException) {
            conn = null
        }
        return conn
    }

    fun SQLWHConn(): Connection? {
        if (host.isBlank() || dbName2.isBlank() || usrName.isBlank() || password.isBlank()) return null

        var conn: Connection? = null
        var connStr: String? = null

        StrictMode.ThreadPolicy.Builder().permitAll().build().let {
            StrictMode.setThreadPolicy(it)
        }

        try {
            Class.forName("net.sourceforge.jtds.jdbc.Driver")
            connStr = "jdbc:jtds:sqlserver://${host}:${port};" +
                    "databaseName=${dbName2};user=${usrName};password=${password};"
            conn = DriverManager.getConnection(connStr)

        } catch (e: SQLException) {
            conn = null
        }
        return conn
    }


    fun checkPackingReq(conn: Connection, requestNo:String): Boolean {
        val statement = conn.createStatement()
        val result =  statement.executeQuery("DELETE TBL_PACKING_DATA WHERE RequestNo = '$requestNo' ").toString()
        val rowsAffected:Int = result.toInt()
        if (rowsAffected > 0)
        {
            return true
        }

        statement.close()

        return false
    }

    /**
     * FIXED: Delete packing request data for a specific RequestNo AND CartonNo combination
     * This prevents deleting data from other cartons with the same request number
     *
     * @param requestNo The request number to delete
     * @param cartonNo The carton number to delete
     * @return Boolean indicating success (true if rows deleted or connection successful)
     */
    fun deletePackingReq(requestNo: String, cartonNo: String): Boolean {
        var conn: Connection? = null
        var statement: PreparedStatement? = null
        var result = false

        try {
            conn = SQLWHConn()

            if (conn != null) {
                // FIXED: Added CartonNo to WHERE clause to only delete this specific carton
                val sql = "DELETE FROM TBL_PACKING_DATA WHERE RequestNo = ? AND CartonNo = ?"
                statement = conn.prepareStatement(sql)
                statement.setString(1, requestNo.trimEnd())
                statement.setString(2, cartonNo.trimEnd())

                val rowsAffected = statement.executeUpdate()

                // Return true if operation succeeded (even if 0 rows deleted - means clean slate)
                result = true
            }
        } catch (ex: Exception) {
            ex.printStackTrace()
            result = false
        } finally {
            try {
                statement?.close()
                conn?.close()
            } catch (ex: Exception) {
                ex.printStackTrace()
            }
        }

        return result
    }

    fun saveProductData(conn:Connection,data:ProductScan):Int
    {
        var result: Int = 0
        val TABLE_NAME:String = "TBL_PROD_DATA"
        val sql = "INSERT INTO $TABLE_NAME VALUES (?,?,?,?,?,?,?)"
        try {
            val preStatement = conn.prepareStatement(sql)

            preStatement.setString(1, data.ScanBy)
            preStatement.setString(2, data.PartNo)
            preStatement.setString(3, data.LotNo)
            preStatement.setString(4, data.PkgID)
            preStatement.setInt(5, data.Qty)
            preStatement.setString(6, data.ScanDate)
            preStatement.setInt(7, data.SeqNo)
            result = preStatement.executeUpdate()
        }
        catch (ex:Exception){
            result = 0
        }
        return result
    }


    fun saveData1(conn: Connection,DataArray:ArrayList<ProductScan>): Int {
        var result: Int = 0
        val TABLE_NAME:String = "TBL_PROD_DATA"
        val sql = "INSERT INTO $TABLE_NAME VALUES (?,?,?,?,?,?,?)"
        try {
            val preStatement = conn.prepareStatement(sql)
            var N2 :Int= 0
            for (i in 0 until DataArray.size)
            {
                preStatement.setString(1, DataArray[i].ScanBy)
                preStatement.setString(2, DataArray[i].PartNo)
                preStatement.setString(3, DataArray[i].LotNo)
                preStatement.setInt(4, DataArray[i].Qty)
                preStatement.setString(5, DataArray[i].PkgID)
                preStatement.setString(6, DataArray[i].ScanDate)
                preStatement.setInt(8, DataArray[i].SeqNo)
                preStatement.executeUpdate()
                result++
            }
        } catch (ex: Exception) {
            result = 0
        }
        return result
    }

    fun saveData(conn: Connection,DataArray:ArrayList<ProductScan>): Int {
        var result: Int = 0
        val TABLE_NAME:String = "TBL_PROD_DATA"
        val sql = "INSERT INTO $TABLE_NAME VALUES (?,?,?,?,?,?,?)"
        try {
            val preStatement = conn.prepareStatement(sql)
            var N2 :Int= 0
            for (i in 0 until DataArray.size)
            {
                preStatement.setString(1, DataArray[i].ScanBy)
                preStatement.setString(2, DataArray[i].PartNo)
                preStatement.setString(3, DataArray[i].LotNo)
                preStatement.setInt(4, DataArray[i].Qty)
                preStatement.setString(5, DataArray[i].PkgID)
                preStatement.setString(6, DataArray[i].ScanDate)
                preStatement.setInt(8, DataArray[i].SeqNo)
                preStatement.addBatch()
                result++
            }
            result = preStatement.executeBatch().size
        } catch (ex: Exception) {
            result = 0
            val x = ex.message.toString()
        }
        val A = result
        return result
    }

    fun savePackingData(conn:Connection,data:PackingList):Int
    {
        var result: Int = 0
        val TABLE_NAME:String = "TBL_PACKING_DATA"
        val sql = "INSERT INTO $TABLE_NAME VALUES (?,?,?,?,?,?,?)"
        try {
            val preStatement = conn.prepareStatement(sql)
            preStatement.setString(1, data.RequestNo.trimEnd())
            preStatement.setString(2, data.PartNo.trimEnd())
            preStatement.setString(3, data.LotNo.trimEnd())
            preStatement.setInt(4, data.Qty)
            preStatement.setString(5, data.ScanDate.trimEnd())
            preStatement.setString(6, data.ScanBy.trimEnd())
            preStatement.setInt(7, data.SeqNo)
            result = preStatement.executeUpdate()
        }
        catch (ex:Exception){
            result = 0
        }
        return result
    }

    fun getLabelData(conn: Connection,mfg_LotNo:String): ArrayList<LabelData> {
        val sql = "SELECT * FROM TBL_LABEL_DATA WHERE MFG_LOTNO = ?"
        val newArray = ArrayList<LabelData>()

        conn.prepareStatement(sql).use { statement ->
            statement.setString(1, mfg_LotNo)
            statement.executeQuery().use { dataSet ->
                while (dataSet.next()) {
                    val mfg_lotno = dataSet.getString("MFG_LOTNO")
                    val mfg_partno = dataSet.getString("MFG_PARTNO")
                    val endusr_partno = dataSet.getString("ENDUSR_PARTNO")
                    val endusr_lotno = dataSet.getString("ENDUSR_LOTNO")
                    val total_qty = dataSet.getString("TOTAL_QTY").toInt()
                    newArray.add(LabelData(mfg_lotno, mfg_partno, endusr_partno, endusr_lotno, total_qty, "", "", "", "", PLPSeqNo = ""))
                }
            }
        }
        return newArray
    }

    //=====================================================================

    //=====================================================================

}
