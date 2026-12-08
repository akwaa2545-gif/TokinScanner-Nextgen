// FG_Picking.kt - UPDATED with cross-request lot validation fix
//
// KEY CHANGE: Line ~250
// OLD: if (!db.inLotList(lotno)) {
// NEW: if (!db.inLotList(lotno, RequestNo)) {
//
// This ensures lots can only be scanned for their correct request number

package com.sungsan.thaiscannerv1

import android.database.Cursor
import android.graphics.Color
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale
import kotlin.properties.Delegates
import java.text.SimpleDateFormat
import java.util.*

class FG_Picking : ScannerActivity() {

    private lateinit var mp: MediaPlayer
    private var dbFlg by Delegates.notNull<Boolean>()
    private lateinit var db: DBHelper
    private lateinit var SqlDB: SQLServer
    private lateinit var lotno: String
    private lateinit var qty: String
    private lateinit var partno: String
    private lateinit var boxID: String
    private var newArray = ArrayList<PickingList>()
    private lateinit var recyclerView: RecyclerView
    private lateinit var btn_backToHome: ImageView
    private lateinit var btn_clearData: ImageView
    private lateinit var btn_saveData: ImageView
    private lateinit var txt_Home: TextView
    private lateinit var txt_Clear: TextView
    private lateinit var txt_Save: TextView
    private lateinit var ScanBy: String
    private lateinit var userId: String
    private lateinit var ScanDate: String
    private var rowCnt by Delegates.notNull<Int>()
    private lateinit var org_partno: String
    private lateinit var myData: ProductScan
    private lateinit var myProgress: ProgressBar
    private var backToHomeFlg: Boolean = false
    private var CartonNo: String = ""
    private var RequestNo: String = ""
    private var Req_PartNo: String = ""
    private var TotalQTy: Int = 0
    private var TotalPickQTy: Int = 0
    private var LotCnt: Int = 0

    private var PKFlg: Boolean = false
    private var tv_pkno: TextView? = null
    private var tv_partno: TextView? = null
    private var tv_total_qty: TextView? = null
    private var tv_total_lot: TextView? = null
    private var tv_ttl_pickqty: TextView? = null
    private var tv_carton_no: TextView? = null

    private var scanCount = 0
    private var hasExplicitBoxID = false

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_fg_picking)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        //==========================================================
        val toolTitle = findViewById<TextView>(R.id.tb_title)
        toolTitle.text = "FG Picking Data"

        btn_backToHome = findViewById(R.id.btn_home)
        btn_clearData = findViewById<ImageView>(R.id.btn_cLear)
        btn_saveData = findViewById(R.id.btn_save)
        txt_Home = findViewById(R.id.txt_Home)
        txt_Clear = findViewById(R.id.txt_Clear)
        txt_Save = findViewById(R.id.txt_save)

        // FG Picking: Home = home icon, Clear = trash icon, no Save button
        btn_backToHome.setImageResource(R.drawable.ic_home)
        txt_Home.text = "Home"
        btn_clearData.setImageResource(R.drawable.ic_delete_forever)
        txt_Clear.text = "Clear"

        // Hide save button completely for FG Picking
        btn_saveData.visibility = View.GONE
        txt_Save.visibility = View.GONE

        myProgress = findViewById(R.id.save_progressBar)
        myProgress.visibility = View.GONE

        //==========================================================
        db = DBHelper(this)
        recyclerView = findViewById(R.id.pk_recyclerView)

        try {
            db.clearTable(1)
            rowCnt = 0
        } catch (ex: Exception) {
            Sound("Error")
            Dialog("ERROR!", ("Error!: Delete table fail " + ex.message.toString()), 1)
        }

        //=========================================================
        tv_pkno = findViewById(R.id.tv_pk_no)
        tv_partno = findViewById(R.id.tv_part_no)
        tv_total_qty = findViewById(R.id.tv_total_qty)
        tv_ttl_pickqty = findViewById(R.id.tv_ttl_pickqty)
        tv_total_lot = findViewById(R.id.tv_total_lot)
        tv_carton_no = findViewById(R.id.tv_carton_no)

        val Red = "#FF1744"
        val Teal800 = "#00695C"

        //=========================================================
        userId = intent.getStringExtra("ScanBy").toString()
        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)

        backToHomeFlg = false
        ClearAllData()
        EditTextBarcode.requestFocus()

        EditTextBarcode.setOnKeyListener(View.OnKeyListener { v, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP) {
                try {
                    var product: String? = null
                    if (PKFlg == false) {
                        product = CheckPKBarcode(EditTextBarcode.text.toString().trimEnd())
                    } else {
                        product = CheckProdBarcode(EditTextBarcode.text.toString().trimEnd())
                    }

                    if (product == "XPK") {
                        Dialog("ERROR!", "Invalid Packing Request Barcode ", 1)
                        EditTextBarcode.text.clear()
                        EditTextBarcode.requestFocus()
                        return@OnKeyListener false
                    }

                    if (product == "X") {
                        Dialog("ERROR!", "Invalid label Barcode ", 1)
                        EditTextBarcode.text.clear()
                        EditTextBarcode.requestFocus()
                        return@OnKeyListener false
                    }

                    if (product == "PK") {
                        val barcodeData = EditTextBarcode.text.split(",")
                        val requestNo = barcodeData[0].replace("Z", "").trim()
                        val hasCarton = barcodeData[1].trim().startsWith("B")
                        val partIndex = if (hasCarton) 2 else 1
                        val cartonNo = if (hasCarton) barcodeData[1].trim().removePrefix("B") else ""
                        val partNo = barcodeData[partIndex].replace("1P", "").trim()
                        val totalQty = barcodeData[partIndex + 1].replace("Q", "").trim().toIntOrNull()
                        require(totalQty != null && totalQty > 0) { "Invalid Barcode (Total Qty = 0)" }
                        val lots = parsePackingRequestLots(barcodeData.drop(partIndex + 2))
                        val scanDate = getCurrentDateTime()
                        check(db.savePackingRequest(requestNo, partNo, ScanBy, scanDate, lots)) {
                            "Could not save the packing request."
                        }

                        RequestNo = requestNo
                        Req_PartNo = partNo
                        CartonNo = cartonNo
                        TotalQTy = totalQty
                        ScanDate = scanDate
                        PKFlg = true
                        LotCnt = lots.size
                        org_partno = partNo
                        tv_pkno!!.text = requestNo
                        tv_partno!!.text = partNo
                        tv_total_qty!!.text = "%,d".format(Locale.US, totalQty)
                        tv_carton_no?.text = cartonNo
                        tv_total_lot!!.text = if (LotCnt > 1) "($LotCnt Lots)" else "($LotCnt Lot)"

                        recyclerView.layoutManager = LinearLayoutManager(this)
                        recyclerView.setHasFixedSize(true)
                        displayPickingList()
                        EditTextBarcode.text.clear()
                        EditTextBarcode.requestFocus()
                        buttonAllow()
                        playScanAccepted()
                    } else {
                        // Product scanning logic
                        if (product == "TA") {
                            val countOfComma: Int = EditTextBarcode.text.toString().filter { it == ',' }.length
                            val mString = EditTextBarcode.text.split(",").toTypedArray()

                            // Handle both formats:
                            // 2 commas: 1T{lotno},Q{qty},1P{partno}
                            // 3 commas: 1T{lotno},Q{qty},1P{partno},B{boxid}
                            lotno = mString[0].replace("1T", "").trim()
                            qty = mString[1].replace("Q", "").trim()
                            partno = mString[2].replace("1P", "").trim()

                            // Check if boxID is provided (3 commas format)
                            if (countOfComma == 3 && mString.size >= 4) {
                                boxID = mString[3].replace("B", "").trim()
                                hasExplicitBoxID = true
                            } else {
                                // No explicit box ID in barcode - generate unique ID per scan
                                // to avoid PRIMARY KEY collision in tbl_product (ScanBy, LotNo, PkgID)
                                boxID = (scanCount + 1).toString().padStart(3, '0')
                                hasExplicitBoxID = false
                            }
                        }

                        if (product == "SC") {
                            val myBarcode = EditTextBarcode.text.trimEnd()
                            lotno = myBarcode.substring(0, 9).trim()
                            boxID = myBarcode.substring(10, 15).trim()  // T1009, T1010, etc.
                            partno = myBarcode.substring(15, 37).trim()
                            qty = myBarcode.substring(37, 44).trim()    // Always use 37-44 for quantity
                            hasExplicitBoxID = true
                        }

                        //====================================================================
                        // FIXED: Added RequestNo parameter to check lot belongs to THIS request
                        if (!db.inLotList(lotno, RequestNo, partno)) {
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()
                            Dialog(
                                "Error Wrong Lot Number!",
                                "Lot No: $lotno is NOT in Packing Request $RequestNo!\n\n" +
                                        "This lot belongs to a different request or\n" +
                                        "was not included in the PK barcode.\n\n" +
                                        "Current Request: $RequestNo\n" +
                                        "Part No: $Req_PartNo\n\n" +
                                        "Please scan the correct lot from THIS packing request.",
                                1
                            )
                            return@OnKeyListener false
                        }

                        //====================================================================
                        // Duplicate check:
                        // - TA without boxID: allow same lot+qty only if packing request has more rows for it than already scanned
                        // - TA with explicit boxID or SC: check LotNo + Qty + BoxID (exact label match)
                        val alreadyScanned = if (!hasExplicitBoxID) {
                            db.checkDuplicateLotQtyWithLimit(lotno, qty.toInt(), ScanBy, RequestNo)
                        } else {
                            db.checkDuplicateLotQtyBox(lotno.toString(), qty.toInt(), boxID, ScanBy)
                        }

                        if (alreadyScanned) {
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()

                            Dialog(
                                "Duplicate Scan!",
                                "This exact label has already been scanned!\n\n" +
                                        "Lot No: $lotno\n" +
                                        "Qty: ${"%,d".format(Locale.US, qty.toInt())}\n" +
                                        (if (hasExplicitBoxID) "Box ID: $boxID\n\n" else "\n") +
                                        "The same label cannot be scanned twice.\n" +
                                        "Please scan a different label.",
                                1
                            )
                            return@OnKeyListener false
                        }

                        val remainingQty = db.confirmLot(lotno)

                        if (remainingQty > 0) {
                            // Check if scanned quantity exceeds remaining
                            if (qty.toInt() > remainingQty) {
                                Dialog(
                                    "Quantity Exceeds Requirement!",
                                    "Scanned Qty: ${"%,d".format(Locale.US, qty.toInt())}\n" +
                                            "Remaining Qty: ${"%,d".format(Locale.US, remainingQty)}\n\n" +
                                            "The scanned quantity is more than what's needed!\n\n" +
                                            "Lot No: $lotno",
                                    1
                                )
                                EditTextBarcode.text.clear()
                                EditTextBarcode.requestFocus()
                                return@OnKeyListener false
                            }

                            // Allow scan - quantity is valid and within remaining requirement
                            val saveSuccess = db.saveProduct(
                                ScanBy,
                                partno,
                                lotno,
                                boxID,
                                qty.toInt(),
                                ScanDate,
                                rowCnt
                            )

                            if (!saveSuccess) {
                                // Insert failed - duplicate detected by database
                                Dialog(
                                    "Duplicate Detected!",
                                    "This scan was not saved (duplicate detected).\n\n" +
                                            "Lot No: $lotno\n" +
                                            "Qty: ${"%,d".format(Locale.US, qty.toInt())}\n" +
                                            "Box ID: $boxID",
                                    1
                                )
                                EditTextBarcode.text.clear()
                                EditTextBarcode.requestFocus()
                                return@OnKeyListener false
                            }

                            scanCount++
                            TotalPickQTy = TotalPickQTy + qty.toInt()
                            // Don't update carton here - it should remain from PK scan

                        } else if (remainingQty == 0) {
                            // Lot picking is already complete
                            Dialog(
                                "Already Scanned!",
                                "Lot No: $lotno\n\n" +
                                        "This lot has been fully picked.\n" +
                                        "All required quantity has been scanned.",
                                1
                            )
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()
                            return@OnKeyListener false

                        } else {
                            // remainingQty < 0 means error or lot not found
                            Dialog(
                                "Error!",
                                "Cannot verify Lot No ($lotno)",
                                1
                            )
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()
                            return@OnKeyListener false
                        }

                        //====================================================================
                        tv_ttl_pickqty!!.text = "%,d".format(Locale.US, TotalPickQTy)
                        if (TotalPickQTy == TotalQTy) {
                            tv_ttl_pickqty!!.setTextColor(Color.parseColor(Teal800))
                            ScanCompleted()
                        } else {
                            tv_ttl_pickqty!!.setTextColor(Color.parseColor(Red))
                        }

                        //===== Recyclerview =====================================
                        recyclerView.layoutManager = LinearLayoutManager(this)
                        recyclerView.setHasFixedSize(true)
                        displayPickingList()
                        EditTextBarcode.text.clear()
                        EditTextBarcode.requestFocus()
                        buttonAllow()
                        playScanAccepted()
                    }

                } catch (ex: Exception) {
                    Dialog("ERROR!", ("Error 1: " + ex.message.toString()), 1)
                    EditTextBarcode.text.clear()
                    EditTextBarcode.requestFocus()
                }

                return@OnKeyListener true
            }
            false
        })

        //================================================================================================
        btn_backToHome.setOnClickListener {
            dbFlg = db.getProdCount()
            if (dbFlg) {
                backToHomeFlg = true
                Sound("Beep")
                Dialog("Confirmation", "Are you sure you want to exit?", 2)
            } else {
                finish()
            }
        }

        //================================================================================================
        btn_clearData.setOnClickListener {
            if (LotCnt > 0 || TotalPickQTy > 0) {
                Sound("Beep")
                Dialog("Confirmation!", "Are you sure you want to clear the data?", 3)
            }
        }
        //================================================================================================
    }

    //=========================================================================================
    @RequiresApi(Build.VERSION_CODES.O)
    private fun getCurrentDateTime(): String {
        val date = Date()
        val formatter = "yyyy-MM-dd HH:mm:ss"
        val DateFormat = SimpleDateFormat(formatter, Locale.getDefault())
        return DateFormat.format(date)
    }

    private fun Sound(SoundOpt: String) {
        if (SoundOpt == "Error") {
            mp = MediaPlayer.create(this, R.raw.error)
        }
        if (SoundOpt == "Done") {
            mp = MediaPlayer.create(this, R.raw.work_fine)
        }
        if (SoundOpt == "Beep") {
            mp = MediaPlayer.create(this, R.raw.beeb)
        }
        mp.start()
    }

    private fun Dialog(Title: String, Message: String, Opt: Int) {
        val builder = AlertDialog.Builder(this)
        builder.setMessage(Message)
        builder.setTitle(Title)
        builder.setCancelable(false)

        if (Opt == 1) {
            builder.setNegativeButton("OK") { dialog, which ->
                dialog.cancel()
            }
        }

        if (Opt == 2) {
            builder.setNegativeButton("Yes") { dialog, which ->
                ClearAllData()
                if (backToHomeFlg) {
                    finish()
                }
                dialog.dismiss()
            }
            builder.setPositiveButton("No") { dialog, which ->
                dialog.dismiss()
            }
        }

        if (Opt == 3) {
            builder.setNegativeButton("Yes") { dialog, which ->
                ClearAllData()
                dialog.dismiss()
            }
            builder.setPositiveButton("No") { dialog, which ->
                dialog.dismiss()
            }
        }

        val alertDialog = builder.create()
        alertDialog.show()
    }

    private fun buttonAllow() {
        if (LotCnt == 0) {
            val color: Int = ContextCompat.getColor(this, R.color.Gray500)
            btn_clearData.setColorFilter(color)
            txt_Clear.setTextColor(color)
            btn_clearData.isEnabled = false
        } else {
            val color: Int = ContextCompat.getColor(this, R.color.white)
            btn_clearData.setColorFilter(color)
            txt_Clear.setTextColor(color)
            btn_clearData.isEnabled = true
        }
    }
    fun ClearAllData() {
        val formatter1 = "yyyyMMdd"
        val DateFormat1 = SimpleDateFormat(formatter1, Locale.getDefault())
        val myRandom = (1..999).random().toString().padStart(3, '0')
        val date = Date()
        val yyyyMMdd = DateFormat1.format(date)
        ScanBy = userId + "_" + yyyyMMdd + "_" + myRandom

        scanCount = 0
        hasExplicitBoxID = false
        db.clearTable(1)
        newArray.clear()
        rowCnt = 0
        LotCnt = 0
        PKFlg = false
        tv_pkno!!.text = null
        tv_partno!!.text = null
        tv_carton_no?.text = null
        TotalQTy = 0
        tv_total_qty!!.text = TotalQTy.toString()
        TotalPickQTy = 0
        tv_ttl_pickqty!!.text = TotalPickQTy.toString()
        tv_total_lot!!.text = null
        CartonNo = ""
        buttonAllow()
        Sound("Done")

        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        EditTextBarcode.text.clear()
        EditTextBarcode.isEnabled = true
        EditTextBarcode.requestFocus()
        myProgress.visibility = View.GONE
    }

    //=======================================================================================
    fun CheckPKBarcode(barcode: String): String {
        var result = "X"
        if (barcode.length > 0 && barcode.substring(0, 1) != "Z") {
            result = "X"
        } else {
            val countOfComma: Int = barcode.filter { it == ',' }.length
            if (countOfComma >= 4) {
                result = "PK"
            } else {
                result = "XPK"
            }
        }
        return result
    }

    fun CheckProdBarcode(barcode: String): String {
        var result = "X"
        if (barcode.length >= 2 && barcode.substring(0, 2) != "1T" &&
            barcode.trimEnd().length != 56) {
            result = "X"
        } else {
            if (barcode.length >= 2 && barcode.substring(0, 2) == "1T") {
                val countOfComma: Int = barcode.filter { it == ',' }.length
                // Accept both 2 and 3 comma formats
                if (countOfComma == 2 || countOfComma == 3) {
                    result = "TA"
                } else {
                    result = "X"
                }
            } else {
                result = "SC"
            }
        }
        return result
    }

    private fun displayPickingList() {
        val newCursor: Cursor? = db.getPacking()
        newArray = ArrayList<PickingList>()
        while (newCursor!!.moveToNext()) {
            val seqNo = newCursor.getString(0).toInt()
            val lotNo = newCursor.getString(1)
            val reqQty = newCursor.getString(2).toInt()
            val pickQty = newCursor.getString(3).toInt()
            val remainty = newCursor.getString(4).toInt()

            newArray.add(PickingList(seqNo, lotNo, reqQty, pickQty, remainty))
        }
        recyclerView.adapter = PickingAdapter(newArray)
    }

    fun ScanCompleted() {
        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        EditTextBarcode.text.clear()
        EditTextBarcode.isEnabled = false
        Dialog("Information", "Scan data is completed!!!", 1)
    }
}