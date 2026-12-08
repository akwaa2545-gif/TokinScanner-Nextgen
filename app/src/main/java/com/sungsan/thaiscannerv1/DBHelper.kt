package com.sungsan.thaiscannerv1
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(context: Context): SQLiteOpenHelper(context,"ScanData.db",null,3){ // Version 3
    override fun onCreate(db: SQLiteDatabase?) {
        db?.execSQL("DROP TABLE IF EXISTS tbl_product")
        db?.execSQL("DROP TABLE IF EXISTS tbl_packing_Data")
        db?.execSQL("DROP TABLE IF EXISTS tbl_Label_Data")

        db?.execSQL(
            "CREATE TABLE tbl_product (" +
                    "ScanBy TEXT NOT NULL," +
                    "LotNo TEXT NOT NULL," +
                    "PkgID TEXT NOT NULL," +
                    "PartNo TEXT, " +
                    "Qty INTEGER," +
                    "SeqNo INTEGER," +
                    "ScanDate TEXT," +
                    "PRIMARY KEY (ScanBy, LotNo, PkgID))"
        )

        // FIXED: Changed primary key to include SeqNo to allow duplicate lot numbers
        db?.execSQL(
            "CREATE TABLE tbl_packing_Data (" +
                    "RequestNo TEXT NOT NULL," +
                    "PartNo TEXT NOT NULL," +
                    "LotNo TEXT NOT NULL," +
                    "Qty INTEGER," +
                    "PickQty INTEGER DEFAULT 0," +
                    "ScanDate TEXT," +
                    "ScanBy TEXT," +
                    "SeqNo INTEGER," +
                    "PRIMARY KEY (RequestNo, PartNo, LotNo, SeqNo))"  // FIXED: Added SeqNo
        )

        db?.execSQL(
            "CREATE TABLE tbl_Label_Data (" +
                    "Mfg_LotNo TEXT NOT NULL," +
                    "Mfg_PartNo TEXT," +
                    "Cust_PartNo TEXT," +
                    "Cust_LotNo TEXT," +
                    "Qty INTEGER," +
                    "ScanDate TEXT," +
                    "ScanBy TEXT," +
                    "Result TEXT," +
                    "PkgID TEXT NOT NULL," +
                    "PLPSeqNo TEXT," +
                    "PRIMARY KEY (Mfg_LotNo, PkgID))"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        // For version 3, recreate tables with correct schema
        db?.execSQL("DROP TABLE IF EXISTS tbl_product")
        db?.execSQL("DROP TABLE IF EXISTS tbl_packing_Data")
        db?.execSQL("DROP TABLE IF EXISTS tbl_Label_Data")
        onCreate(db)
    }

    override fun onDowngrade(db: SQLiteDatabase?, oldVersion: Int, newVersion: Int) {
        db?.execSQL("DROP TABLE IF EXISTS tbl_product")
        db?.execSQL("DROP TABLE IF EXISTS tbl_packing_Data")
        db?.execSQL("DROP TABLE IF EXISTS tbl_Label_Data")
        onCreate(db)
    }

    fun clearTable(opt: Int = 0) {
        val db = this.writableDatabase
        db.execSQL("DELETE FROM tbl_product")
        db.execSQL("DELETE FROM tbl_packing_Data")
        db.execSQL("DELETE FROM tbl_Label_Data")
        db.execSQL("VACUUM")
        db.close()
    }

    // Main saveProduct method - with PickQty tracking
    fun saveProduct(scanBy: String, partNo: String, lotNo: String,
                    boxID: String, qty: Int, scanDate: String, rowCnt: Int): Boolean {
        val db = this.writableDatabase

        try {
            // Insert into tbl_product (scanned items)
            val values = ContentValues()
            values.put("ScanBy", scanBy)
            values.put("PartNo", partNo)
            values.put("LotNo", lotNo)
            values.put("PkgID", boxID)
            values.put("Qty", qty)
            values.put("ScanDate", scanDate)
            values.put("SeqNo", rowCnt)

            // Check insert success - if -1, it failed (duplicate key constraint)
            val insertResult = db.insert("tbl_product", null, values)

            if (insertResult == -1L) {
                // Insert failed - likely duplicate primary key
                // Do NOT update PickQty for duplicates
                db.close()
                return false
            }

            // Only update PickQty if insert was successful
            // Process quantity across multiple rows with same lot number
            var remainingQtyToDistribute = qty

            val cursor = db.rawQuery(
                "SELECT RequestNo, PartNo, LotNo, SeqNo, Qty, PickQty, (Qty - PickQty) as Remaining " +
                        "FROM tbl_packing_Data " +
                        "WHERE LotNo = ? AND (Qty - PickQty) > 0 " +
                        "ORDER BY SeqNo",
                arrayOf(lotNo)
            )

            while (cursor.moveToNext() && remainingQtyToDistribute > 0) {
                val requestNo = cursor.getString(0)
                val partNoRow = cursor.getString(1)
                val lotNoRow = cursor.getString(2)
                val seqNo = cursor.getInt(3)
                val currentPickQty = cursor.getInt(5)
                val remaining = cursor.getInt(6)

                // Calculate how much to add to this row
                val qtyToAdd = minOf(remainingQtyToDistribute, remaining)

                // Update this specific row
                val updateValues = ContentValues()
                updateValues.put("PickQty", currentPickQty + qtyToAdd)

                db.update(
                    "tbl_packing_Data",
                    updateValues,
                    "RequestNo = ? AND PartNo = ? AND LotNo = ? AND SeqNo = ?",
                    arrayOf(requestNo, partNoRow, lotNoRow, seqNo.toString())
                )

                remainingQtyToDistribute -= qtyToAdd
            }
            cursor.close()
            db.close()
            return true

        } catch (e: Exception) {
            e.printStackTrace()
            try { db.close() } catch (ex: Exception) {}
            return false
        }
    }

    fun getProduct(): Cursor? {
        val db = this.writableDatabase
        return db.rawQuery("SELECT PartNo, LotNo, Qty, PkgID FROM tbl_product", null)
    }

    fun getExistLot(lotno: String, pkgID: String): Boolean {
        val db = this.writableDatabase
        val cursor = db.rawQuery(
            "SELECT * FROM tbl_product WHERE LotNo = ? AND PkgID = ?",
            arrayOf(lotno, pkgID)
        )
        val rowCnt = cursor.count
        cursor.close()
        db.close()
        return rowCnt > 0
    }

    // Main confirmLot method - using PickQty column
    fun confirmLot(lotNo: String): Int {
        val db = this.readableDatabase
        var remainingQty = -1

        try {
            // Sum all quantities for this lot number (handles duplicate lots)
            val cursor = db.rawQuery(
                "SELECT SUM(Qty - PickQty) as Remaining FROM tbl_packing_Data WHERE LotNo = ?",
                arrayOf(lotNo)
            )

            if (cursor.moveToFirst()) {
                remainingQty = cursor.getInt(0)
            }
            cursor.close()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            db.close()
        }

        return remainingQty
    }

    fun getProdCount(): Boolean {
        val db = this.readableDatabase
        val cursor = db.rawQuery("SELECT * FROM tbl_product", null)
        val rowCnt = cursor.count
        cursor.close()
        db.close()
        return rowCnt > 0
    }

    fun getProductData(): ArrayList<ProductScan> {
        val db = this.writableDatabase
        val cursor: Cursor? = db.rawQuery("SELECT * FROM tbl_product", null)
        val newArray = ArrayList<ProductScan>()
        while (cursor!!.moveToNext()) {
            val scanBy = cursor.getString(0)
            val lotNo = cursor.getString(1)
            val pkgID = cursor.getString(2)
            val partNo = cursor.getString(3)
            val qty = cursor.getInt(4)
            val seqNo = cursor.getInt(5)
            val scanDate = cursor.getString(6)
            newArray.add(ProductScan(scanBy, partNo, lotNo, qty, pkgID, scanDate, seqNo))
        }
        cursor.close()
        return newArray
    }

    /**
     * FIXED: Check if a lot number belongs to a specific request number
     * This prevents accepting lots from different requests
     *
     * @param lotNo The lot number to check
     * @param requestNo The request number to validate against
     * @return true if the lot belongs to this request, false otherwise
     *
     * Example:
     * - Request 0003931402: Lot 5M02N01445 ✓ Belongs to this request
     * - Request 0003930401: Lot 5M02N01445 ✗ Belongs to different request
     */
    fun inLotList(lotNo: String, requestNo: String, partNo: String = ""): Boolean {
        val db = this.writableDatabase
        val cursor = if (partNo.isNotEmpty()) {
            db.rawQuery(
                "SELECT * FROM tbl_packing_Data WHERE LotNo = ? AND RequestNo = ? AND PartNo = ?",
                arrayOf(lotNo, requestNo, partNo)
            )
        } else {
            db.rawQuery(
                "SELECT * FROM tbl_packing_Data WHERE LotNo = ? AND RequestNo = ?",
                arrayOf(lotNo, requestNo)
            )
        }
        val rowCnt = cursor.count
        cursor.close()
        db.close()
        return rowCnt > 0
    }

    // Main getPacking method - using PickQty column
    fun getPacking(): Cursor? {
        val db = this.writableDatabase
        return db.rawQuery(
            "SELECT SeqNo, LotNo, Qty as ReqQty, " +
                    "PickQty, " +
                    "(Qty - PickQty) as RemainQty " +
                    "FROM tbl_packing_Data " +
                    "ORDER BY SeqNo",
            null
        )
    }

    fun checkData(requestNo: String): Boolean {
        val db = this.writableDatabase
        val cursor = db.rawQuery(
            "SELECT COUNT(DISTINCT(RequestNo)) FROM tbl_packing_Data WHERE RequestNo = ?",
            arrayOf(requestNo)
        )
        val rowCnt = cursor.count
        cursor.close()
        db.close()
        return rowCnt > 0
    }

    fun getPackingData(requestNo: String): ArrayList<PackingList> {
        val db = this.writableDatabase
        val cursor: Cursor? = db.rawQuery(
            "SELECT * FROM tbl_packing_Data WHERE RequestNo = ?",
            arrayOf(requestNo)
        )
        val newArray = ArrayList<PackingList>()

        while (cursor!!.moveToNext()) {
            val partNo = cursor.getString(1)
            val lotNo = cursor.getString(2)
            val qty = cursor.getInt(3)
            val scanDate = cursor.getString(5)
            val scanBy = cursor.getString(6)
            val seqNo = cursor.getInt(7)
            newArray.add(PackingList(requestNo, partNo, lotNo, qty, scanDate, scanBy, seqNo))
        }
        cursor.close()
        return newArray
    }

    fun isScanFinished(reqQty: Int): Boolean {
        val db = this.writableDatabase
        val cursor: Cursor? = db.rawQuery("SELECT SUM(Qty) FROM tbl_product", null)
        var scanQty = 0
        if (cursor != null && cursor.moveToFirst()) {
            scanQty = cursor.getInt(0)
        }
        cursor?.close()
        db.close()
        return scanQty == reqQty
    }

    fun savePackingRequest(
        requestNo: String,
        partNo: String,
        scanBy: String,
        scanDate: String,
        lots: List<Pair<String, Int>>
    ): Boolean {
        require(lots.isNotEmpty())
        val db = writableDatabase
        db.beginTransaction()
        try {
            for ((index, lot) in lots.withIndex()) {
                val values = ContentValues()
                values.put("RequestNo", requestNo)
                values.put("PartNo", partNo)
                values.put("LotNo", lot.first)
                values.put("Qty", lot.second)
                values.put("PickQty", 0)
                values.put("ScanBy", scanBy)
                values.put("ScanDate", scanDate)
                values.put("SeqNo", index + 1)
                if (db.insert("tbl_packing_Data", null, values) == -1L) return false
            }
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun saveLabelData(mfgLotNo: String, mfgPartNo: String, custPartNo: String,
                      custLotNo: String, qty: Int, scanDate: String, scanBy: String,
                      result: String, pkgID: String, plpSeqNo: String): Boolean {
        val db = this.writableDatabase
        val cv = ContentValues()
        cv.put("Mfg_LotNo", mfgLotNo)
        cv.put("Mfg_PartNo", mfgPartNo)
        cv.put("Cust_PartNo", custPartNo)
        cv.put("Cust_LotNo", custLotNo)
        cv.put("Qty", qty)
        cv.put("ScanDate", scanDate)
        cv.put("ScanBy", scanBy)
        cv.put("Result", result)
        cv.put("PkgID", pkgID)
        cv.put("PLPSeqNo", plpSeqNo)
        val insertResult = db.insert("tbl_Label_Data", null, cv)
        return insertResult != -1L
    }

    fun updateLabelData(lotno: String, pkgID: String, result: String, plpSeqNo: String): Boolean {
        val db = this.writableDatabase
        val cv = ContentValues()
        cv.put("Result", result)
        cv.put("PLPSeqNo", plpSeqNo)
        val updateResult = db.update(
            "tbl_Label_Data",
            cv,
            "Mfg_LotNo = ? AND PkgID = ?",
            arrayOf(lotno, pkgID)
        )
        return updateResult > 0
    }

    fun getExistLabelData(lotno: String, pkgID: String): Boolean {
        val db = this.writableDatabase
        val cursor = db.rawQuery(
            "SELECT * FROM tbl_Label_Data WHERE Mfg_LotNo = ? AND PkgID = ?",
            arrayOf(lotno, pkgID)
        )
        val rowCnt = cursor.count
        cursor.close()
        db.close()
        return rowCnt > 0
    }

    fun getLabelData1(): ArrayList<DispLabelData> {
        val db = this.writableDatabase
        val cursor: Cursor? = db.rawQuery("SELECT * FROM tbl_Label_Data", null)
        val newArray = ArrayList<DispLabelData>()
        while (cursor!!.moveToNext()) {
            val mfgPartNo = cursor.getString(0)
            val mfgLotNo = cursor.getString(1)
            val custPartNo = cursor.getString(2)
            val custLotNo = cursor.getString(3)
            val qty = cursor.getInt(4)
            val scanDate = cursor.getString(5)
            val scanBy = cursor.getString(6)
            val result = cursor.getString(7)
            val pkgID = cursor.getString(8)
            val plpSeqNo = cursor.getString(9)
            newArray.add(DispLabelData(mfgPartNo, mfgLotNo, custPartNo, custLotNo, qty, scanDate, scanBy, result, pkgID, plpSeqNo))
        }
        cursor.close()
        return newArray
    }

    fun getExistPLPData(plpSeqNo: String): Boolean {
        val db = this.writableDatabase
        val cursor = db.rawQuery(
            "SELECT * FROM tbl_Label_Data WHERE PLPSeqNo = ?",
            arrayOf(plpSeqNo)
        )
        val rowCnt = cursor.count
        cursor.close()
        db.close()
        return rowCnt > 0
    }

    fun getLabelData(): Cursor? {
        val db = this.writableDatabase
        return db.rawQuery("SELECT * FROM tbl_Label_Data", null)
    }

    fun getLabelData2(): ArrayList<LabelData> {
        val db = this.writableDatabase
        val cursor: Cursor? = db.rawQuery("SELECT * FROM tbl_Label_Data", null)
        val newArray = ArrayList<LabelData>()
        while (cursor!!.moveToNext()) {
            val mfgLotNo = cursor.getString(0)
            val mfgPartNo = cursor.getString(1)
            val custPartNo = cursor.getString(2)
            val custLotNo = cursor.getString(3)
            val qty = cursor.getInt(4)
            val scanDate = cursor.getString(5)
            val scanBy = cursor.getString(6)
            val result = cursor.getString(7)
            val pkgID = cursor.getString(8)
            val plpSeqNo = cursor.getString(9)
            newArray.add(LabelData(mfgLotNo, mfgPartNo, custPartNo, custLotNo, qty, scanDate, scanBy, result, pkgID, plpSeqNo))
        }
        cursor.close()
        return newArray
    }

    fun getLabelCount(): Boolean {
        val db = this.readableDatabase
        val cursor = db.rawQuery("SELECT * FROM tbl_Label_Data", null)
        val rowCnt = cursor.count
        cursor.close()
        db.close()
        return rowCnt > 0
    }

    /**
     * Check if a lot number with specific quantity has already been scanned in current session
     * Returns true if this exact lot+qty combination exists in the current work session
     * This allows same lot number to be scanned multiple times with different quantities
     *
     * IMPORTANT: Only checks within current ScanBy session to prevent conflicts between
     * different work orders or different users
     *
     * Example (within same session):
     * - Lot 6A15N05708 with 10,000 pcs → First scan ✓ (allowed)
     * - Lot 6A15N05708 with 2,000 pcs → First scan ✓ (allowed, different quantity)
     * - Lot 6A15N05708 with 10,000 pcs → Second scan ✗ (blocked, duplicate in this session)
     *
     * Example (different sessions):
     * - Session A: Lot 6A15N05708, Qty 10,000 → ✓ Allowed
     * - Session B: Lot 6A15N05708, Qty 10,000 → ✓ Allowed (different session)
     */
    fun checkDuplicateLotQty(lotNo: String, qty: Int, scanBy: String): Boolean {
        val db = this.readableDatabase
        var result = false

        try {
            val cursor = db.rawQuery(
                "SELECT COUNT(*) as cnt FROM tbl_product WHERE LotNo = ? AND Qty = ? AND ScanBy = ?",
                arrayOf(lotNo, qty.toString(), scanBy)
            )

            if (cursor.moveToFirst()) {
                val count = cursor.getInt(0)
                result = count > 0
            }

            cursor.close()
        } catch (ex: Exception) {
            ex.printStackTrace()
            result = false
        } finally {
            db.close()
        }

        return result
    }

    /**
     * Check if a lot number with specific quantity AND box ID has already been scanned in current session
     * This is stricter than checkDuplicateLotQty as it also checks the box ID
     *
     * Use this for TA barcodes where multiple physical labels can have the same lot+qty
     * but different box IDs
     *
     * Example (within same session):
     * - Lot ABC, Qty 1000, Box 001 → First scan ✓ (allowed)
     * - Lot ABC, Qty 1000, Box 002 → First scan ✓ (allowed, different box)
     * - Lot ABC, Qty 1000, Box 001 → Second scan ✗ (blocked, duplicate box)
     */
    fun checkDuplicateLotQtyBox(lotNo: String, qty: Int, pkgID: String, scanBy: String): Boolean {
        val db = this.readableDatabase
        var result = false

        try {
            val cursor = db.rawQuery(
                "SELECT COUNT(*) as cnt FROM tbl_product WHERE LotNo = ? AND Qty = ? AND PkgID = ? AND ScanBy = ?",
                arrayOf(lotNo, qty.toString(), pkgID, scanBy)
            )

            if (cursor.moveToFirst()) {
                val count = cursor.getInt(0)
                result = count > 0
            }

            cursor.close()
        } catch (ex: Exception) {
            ex.printStackTrace()
            result = false
        } finally {
            db.close()
        }

        return result
    }

    /**
     * Check duplicate for TA barcodes without explicit boxID.
     * Compares how many times this lot+qty has been scanned vs how many
     * rows in the packing request require it.
     *
     * Returns true (duplicate = blocked) only when:
     *   scannedCount >= requiredCount  (all required slots for this lot+qty are filled)
     *
     * Special cases:
     * - If requiredCount == 0 (no exact lot+qty row found, e.g. qty mismatch in packing data):
     *   fall back to checking lot-only counts to avoid the 0>=0=true false-block on first scan.
     * - If scannedCount == 0: ALWAYS allow (first scan is never a duplicate)
     */
    fun checkDuplicateLotQtyWithLimit(lotNo: String, qty: Int, scanBy: String, requestNo: String): Boolean {
        val db = this.readableDatabase
        var result = false

        try {
            // Count how many times this lot+qty has already been scanned in current session
            val scanCursor = db.rawQuery(
                "SELECT COUNT(*) FROM tbl_product WHERE LotNo = ? AND Qty = ? AND ScanBy = ?",
                arrayOf(lotNo, qty.toString(), scanBy)
            )
            var scannedCount = 0
            if (scanCursor.moveToFirst()) {
                scannedCount = scanCursor.getInt(0)
            }
            scanCursor.close()

            // First scan is NEVER a duplicate - short circuit to avoid any edge case
            if (scannedCount == 0) {
                db.close()
                return false
            }

            // Count how many packing request rows require this exact lot+qty
            val reqCursor = db.rawQuery(
                "SELECT COUNT(*) FROM tbl_packing_Data WHERE LotNo = ? AND Qty = ? AND RequestNo = ?",
                arrayOf(lotNo, qty.toString(), requestNo)
            )
            var requiredCount = 0
            if (reqCursor.moveToFirst()) {
                requiredCount = reqCursor.getInt(0)
            }
            reqCursor.close()

            result = if (requiredCount > 0) {
                // Normal case: block when all required slots for this lot+qty are filled
                scannedCount >= requiredCount
            } else {
                // Fallback when qty doesn't match packing data (e.g. different qty format):
                // count lot rows in packing request (any qty) vs lot scans (any qty)
                val reqLotCursor = db.rawQuery(
                    "SELECT COUNT(*) FROM tbl_packing_Data WHERE LotNo = ? AND RequestNo = ?",
                    arrayOf(lotNo, requestNo)
                )
                var reqLotCount = 0
                if (reqLotCursor.moveToFirst()) {
                    reqLotCount = reqLotCursor.getInt(0)
                }
                reqLotCursor.close()

                val scanLotCursor = db.rawQuery(
                    "SELECT COUNT(*) FROM tbl_product WHERE LotNo = ? AND ScanBy = ?",
                    arrayOf(lotNo, scanBy)
                )
                var scanLotCount = 0
                if (scanLotCursor.moveToFirst()) {
                    scanLotCount = scanLotCursor.getInt(0)
                }
                scanLotCursor.close()

                scanLotCount >= reqLotCount && reqLotCount > 0
            }

        } catch (ex: Exception) {
            ex.printStackTrace()
            result = false
        } finally {
            db.close()
        }

        return result
    }
}

internal fun parsePackingRequestLots(fields: List<String>): List<Pair<String, Int>> {
    val lotFields = if (fields.lastOrNull()?.isBlank() == true) fields.dropLast(1) else fields
    require(lotFields.isNotEmpty() && lotFields.size % 2 == 0) { "Invalid packing request lot list." }
    return lotFields.chunked(2).map { (lotField, quantityField) ->
        val lot = lotField.trim()
        val quantity = quantityField.trim()
        require(lot.startsWith("1T") && quantity.startsWith("Q")) { "Invalid packing request lot list." }
        val lotNo = lot.removePrefix("1T").trim()
        val qty = quantity.removePrefix("Q").trim().toIntOrNull()
        require(lotNo.isNotEmpty() && qty != null) { "Invalid packing request lot list." }
        lotNo to qty
    }
}
