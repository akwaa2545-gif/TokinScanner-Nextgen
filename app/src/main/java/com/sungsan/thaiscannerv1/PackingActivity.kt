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
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale
import kotlin.properties.Delegates
import java.text.SimpleDateFormat
import java.util.*

class PackingActivity : ScannerActivity() {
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
    private lateinit var txt_Home:TextView
    private lateinit var txt_Clear:TextView
    private lateinit var txt_Save:TextView
    private lateinit var ScanBy: String
    private lateinit var userId: String
    private lateinit var ScanDate:String
    private var rowCnt by Delegates.notNull<Int>()
    private lateinit var org_partno:String
    private lateinit var myData: ProductScan
    private lateinit var myProgress: ProgressBar
    private var backToHomeFlg:Boolean = false
    private var CartonNo:String = ""
    private var CartonNo1:String = ""
    private var RequestNo:String = ""
    private var RequestNo1:Int = 0
    private var Req_PartNo:String = ""
    private var TotalQTy:Int = 0
    private var TotalPickQTy:Int = 0
    private var LotCnt:Int = 0

    private var PKFlg:Boolean = false
    private var scanCount = 0
    private var hasExplicitBoxID = false
    private var tv_pkno:TextView? = null
    private var tv_CartonNo:TextView? = null
    private var tv_partno:TextView? = null
    private var tv_total_qty:TextView? = null
    private var tv_total_lot:TextView? = null
    private var tv_ttl_pickqty:TextView? = null

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_packing)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        //==========================================================
        val toolTitle = findViewById<TextView>(R.id.tb_title)
        toolTitle.text = "Packing Data"

        btn_backToHome = findViewById(R.id.btn_home)
        btn_clearData = findViewById<ImageView>(R.id.btn_cLear)
        btn_saveData = findViewById(R.id.btn_save)
        txt_Home = findViewById(R.id.txt_Home)
        txt_Clear = findViewById(R.id.txt_Clear)
        txt_Save = findViewById(R.id.txt_save)
        myProgress = findViewById(R.id.save_progressBar)
        myProgress.visibility = View.GONE
        //==========================================================
        db = DBHelper(this)
        SqlDB = SQLServer()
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
        tv_CartonNo = findViewById(R.id.tv_CartonNo)
        tv_partno = findViewById(R.id.tv_part_no)
        tv_total_qty = findViewById(R.id.tv_total_qty)
        tv_ttl_pickqty = findViewById(R.id.tv_ttl_pickqty)
        tv_total_lot = findViewById(R.id.tv_total_lot)
        val Red = "#FF1744"
        val Teal800 = "#00695C"

        //=========================================================
        userId = intent.getStringExtra("ScanBy").toString()

        var EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        var EditTextCartonNo = findViewById<EditText>(R.id.EditTextCartonNo)
        var TextCartonNo = findViewById<TextView>(R.id.tv_CartonNo)
        var sumQty:Int = 0

        backToHomeFlg = false

        ClearAllData()
        EditTextCartonNo.requestFocus()

        EditTextCartonNo.setOnKeyListener(View.OnKeyListener { v, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP) {
                try {
                    val myBarcode = EditTextCartonNo.text!!.trimEnd()
                    val countOfComma: Int = myBarcode.filter { it == ',' }.length

                    if (countOfComma == 1) {
                        val QRData = EditTextCartonNo.text.split(",").toTypedArray()
                        CartonNo1 = QRData[0].toString().trim()
                        CartonNo = CartonNo1  // Keep both in sync
                        RequestNo1 = QRData[1].toString().trim().toInt()

                        val myRandom = (1..999).random().toString().padStart(3, '0')
                        ScanBy = userId + "_" + CartonNo1 + "_" + myRandom

                        TextCartonNo.isVisible = true
                        TextCartonNo.text = CartonNo1
                        EditTextCartonNo.isVisible = false
                        EditTextCartonNo.isEnabled = false  // Disable to prevent scanning different carton
                        EditTextBarcode.isEnabled = true
                        EditTextBarcode.requestFocus()
                        playScanAccepted()
                    } else {
                        Dialog("ERROR!", ("Error : " + "Invalid Carton No"), 1)
                        EditTextCartonNo.isVisible = true
                        EditTextCartonNo.text!!.clear()
                        EditTextBarcode.isEnabled = false
                        EditTextCartonNo.requestFocus()
                    }

                } catch (ex: Exception) {
                    Dialog("ERROR!", ("Error 1 " + ex.message.toString()), 1)
                    EditTextCartonNo.isVisible = true
                    EditTextCartonNo.text!!.clear()
                    CartonNo = ""
                    CartonNo1 = ""
                    EditTextBarcode.isEnabled = false
                    EditTextCartonNo.requestFocus()
                }

                return@OnKeyListener true
            }
            false
        })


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

                        // Enhanced parsing to handle both barcode formats
                        var dataIndex = 1
                        var barcodeCartonNo = ""
                        val partNo: String
                        val totalQty: Int

                        // Check if second field is Carton No (starts with B) or Part No (starts with 1P)
                        if (barcodeData.size > 1 && barcodeData[1].trim().startsWith("B")) {
                            // Format 1: Z,B,1P,Q,1T,Q,1T,Q...
                            barcodeCartonNo = barcodeData[1].trim().removePrefix("B")
                            partNo = barcodeData[2].replace("1P", "").trim()
                            totalQty = barcodeData[3].replace("Q", "").trim().toInt()
                            dataIndex = 4
                        } else {
                            // Format 2: Z,1P,Q,C or number,1T,Q,1T,Q...
                            partNo = barcodeData[1].replace("1P", "").trim()
                            totalQty = barcodeData[2].replace("Q", "").trim().toInt()

                            // Try to find carton number in remaining fields
                            if (barcodeData.size > 3) {
                                for (i in 3 until barcodeData.size) {
                                    val item = barcodeData[i].trim()

                                    // Stop when we hit lot numbers
                                    if (item.startsWith("1T")) {
                                        dataIndex = i
                                        break
                                    }

                                    // Check for carton number
                                    if (item.startsWith("C")) {
                                        barcodeCartonNo = item.replace("C", "").trim()
                                    } else if (item.matches(Regex("^[0-9]{1,10}$")) && !item.startsWith("Q")) {
                                        barcodeCartonNo = item
                                    }
                                }
                            }
                            if (dataIndex == 1) dataIndex = 4
                        }


                        // Validate Request Number
                        if (RequestNo1 != requestNo.toInt()) {
                            Dialog(
                                "Wrong Request Number!",
                                "Expected Request No: $RequestNo1\n" +
                                        "Scanned Request No: $requestNo\n\n" +
                                        "This packing request does not match the carton!\n" +
                                        "Carton No: $CartonNo1",
                                1
                            )

                            tv_pkno!!.text = ""
                            tv_partno!!.text = ""
                            tv_total_qty!!.text = ""
                            PKFlg = false
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()
                            return@OnKeyListener false
                        } else if (barcodeCartonNo.isNotEmpty() && barcodeCartonNo != CartonNo1) {
                            // Validate Carton Number from PK barcode matches scanned carton
                            Dialog(
                                "Wrong Carton Number!",
                                "Expected Carton No: $CartonNo1\n" +
                                        "Scanned Carton No: $barcodeCartonNo\n\n" +
                                        "This packing request does not match the carton!\n" +
                                        "Request No: $requestNo",
                                1
                            )

                            tv_pkno!!.text = ""
                            tv_partno!!.text = ""
                            tv_total_qty!!.text = ""
                            PKFlg = false
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()
                            return@OnKeyListener false
                        } else {
                            val lots = parsePackingRequestLots(barcodeData.drop(dataIndex))
                            val scanDate = getCurrentDateTime()
                            check(db.savePackingRequest(requestNo, partNo, ScanBy, scanDate, lots)) {
                                "Could not save the packing request."
                            }

                            if (barcodeCartonNo.isNotEmpty()) {
                                TextCartonNo.text = barcodeCartonNo
                                CartonNo = barcodeCartonNo
                            }
                            TextCartonNo.isVisible = true
                            RequestNo = requestNo
                            Req_PartNo = partNo
                            TotalQTy = totalQty
                            ScanDate = scanDate
                            PKFlg = true
                            LotCnt = lots.size
                            org_partno = partNo
                            tv_pkno!!.text = requestNo
                            tv_partno!!.text = partNo
                            tv_total_qty!!.text = "%,d".format(Locale.US, totalQty)
                            tv_total_lot!!.text = if (LotCnt > 1) "($LotCnt Lots)" else "($LotCnt Lot)"

                            //===== Recyclerview =====================================
                            recyclerView.layoutManager = LinearLayoutManager(this)
                            recyclerView.setHasFixedSize(true)
                            displayPickingList()
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()
                            buttonAllow()
                            playScanAccepted()
                        }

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
                            qty = myBarcode.substring(37, 44).trim()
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
                            // Do NOT update display when duplicate is detected
                            return@OnKeyListener false
                        }

                        var remainQty: Int = 0
                        remainQty = db.confirmLot(lotno)

                        if (remainQty > 0) {
                            // Check if scanned quantity exceeds remaining
                            if (qty.toInt() > remainQty) {
                                Dialog(
                                    "Quantity Exceeds Requirement!",
                                    "Scanned Qty: ${"%,d".format(Locale.US, qty.toInt())}\n" +
                                            "Remaining Qty: ${"%,d".format(Locale.US, remainQty)}\n\n" +
                                            "The scanned quantity is more than what's needed!\n\n" +
                                            "Lot No: $lotno",
                                    1
                                )
                                EditTextBarcode.text.clear()
                                EditTextBarcode.requestFocus()
                                // Do NOT update display when error occurs
                                return@OnKeyListener false
                            }

                            rowCnt++  // INCREMENT rowCnt before saving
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
                                rowCnt--  // Roll back rowCnt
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

                            TotalPickQTy = TotalPickQTy + qty.toInt()
                            scanCount++

                            // Only update display AFTER successful save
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
                            return@OnKeyListener true
                        }

                        if (remainQty == 0) {
                            Dialog(
                                "Already Complete!",
                                "Lot No: $lotno\n\n" +
                                        "This lot has been fully picked.\n" +
                                        "All required quantity has been scanned.",
                                1
                            )
                            EditTextBarcode.text.clear()
                            EditTextBarcode.requestFocus()
                            // Do NOT update display when lot already complete
                            return@OnKeyListener false
                        }
                    }

                } catch (ex: Exception) {
                    Dialog("ERROR!", ("Error 1 " + ex.message.toString()), 1)
                    EditTextBarcode.text.clear()
                    EditTextBarcode.requestFocus()
                }

                return@OnKeyListener true
            }
            false
        })

//================================================================================================
        btn_backToHome.setOnClickListener()
        {
            dbFlg = db.getProdCount()
            if (dbFlg) {
                Sound("Beep")
                backToHomeFlg = true
                Dialog("Confirmation", ("Are you sure you want to exit without saving?"), 2)
            } else {
                finish()
            }
        }
        //================================================================================================
        btn_clearData.setOnClickListener() {
            if (LotCnt > 0 && TotalPickQTy == TotalQTy) {
                Sound("Beep")
                Dialog("Confirmation!", "Are you sure you want to clear the data?", 3)
            } else {
                ClearAllData()
            }
        }
        //================================================================================================
        btn_saveData.setOnClickListener()
        {
            ScanDate = getCurrentDateTime()
            myProgress.visibility = View.VISIBLE
            var rows: Int = 0
            var arrSize: Int = 0
            var DataCnt: Int = 0
            var MyStr: String? = null
            val color: Int = ContextCompat.getColor(this, R.color.BlueA400)
            btn_saveData.setColorFilter(color)
            val conn = SqlDB.SQLWHConn()

            try {
                var myArray: ArrayList<PackingList>? = null
                // FIXED: Pass both RequestNo AND CartonNo to only delete this specific carton's data
                val delFlg = SqlDB.deletePackingReq(RequestNo, CartonNo)

                if (conn != null) {
                    myArray = db.getPackingData(RequestNo!!)
                    arrSize = myArray.size
                    val TABLE_NAME:String = "TBL_PACKING_DATA"
                    val sql = "INSERT INTO $TABLE_NAME VALUES (?,?,?,?,?,?,?,?)"
                    conn.autoCommit = false
                    //====================================================
                    val preStatement = conn.prepareStatement(sql)
                    for (i in 0 until myArray.size) {
                        preStatement.setString(1, myArray[i].RequestNo.trimEnd())
                        preStatement.setString(2, myArray[i].PartNo.trimEnd())
                        preStatement.setString(3, myArray[i].LotNo.trimEnd())
                        preStatement.setInt(4, myArray[i].Qty)
                        preStatement.setString(5, ScanDate.trimEnd())
                        preStatement.setString(6, myArray[i].ScanBy.trimEnd())
                        preStatement.setInt(7, myArray[i].SeqNo)
                        preStatement.setString(8, CartonNo.trimEnd())
                        preStatement.addBatch()
                    }
                    DataCnt = preStatement.executeBatch().size

                    if (DataCnt != arrSize) {
                        conn.rollback()
                    } else {
                        conn.commit()
                        ClearAllData()
                        Dialog( "Information","Transfer Data to Server was successful ( " + DataCnt + " )",1)
                    }

                    //=================================================
                } else {
                    Sound("Error")
                    MyStr = "Failed to connect to SQL Server"
                    Dialog("Error!", MyStr,1)
                }
            }
            catch (ex: Exception) {
                Sound("Error")
                Dialog("ERROR!","Error!! x " + ex.message.toString(),1)
            }
            finally {
                conn!!.close()
            }
            myProgress.visibility = View.GONE
        }
        //================================================================================================

    }

    //=========================================================================================
    @RequiresApi(Build.VERSION_CODES.O)
    private fun getCurrentDateTime(): String {
        val date = Date()
        val formatter = "yyyy-MM-dd hh:MM:ss"
        val DateFormat = SimpleDateFormat(formatter, Locale.getDefault())
        val currentDateTime = DateFormat.format(date)
        return currentDateTime
    }

    private  fun Sound(SoundOpt:String)
    {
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

    private fun Dialog(Title:String, Message: String,Opt:Int) {
        val builder = AlertDialog.Builder(this)
        builder.setMessage("$Message")
        builder.setTitle("$Title")
        builder.setCancelable(false)
        if (Opt == 1) {
            builder.setNegativeButton("OK") { dialog, which ->
                dialog.cancel()
            }
        }
        if (Opt == 2)
        {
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

        if (Opt == 3)
        {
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
        if (LotCnt == 0)
        {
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

        if (TotalPickQTy == 0) {
            val color: Int = ContextCompat.getColor(this, R.color.Gray500)
            btn_saveData.setColorFilter(color)
            txt_Save.setTextColor(color)
            btn_saveData.isEnabled = false
        } else if (TotalPickQTy != TotalQTy){
            val color: Int = ContextCompat.getColor(this, R.color.Gray500)
            btn_saveData.setColorFilter(color)
            txt_Save.setTextColor(color)
            btn_saveData.isEnabled = false
        } else {
            val color: Int = ContextCompat.getColor(this, R.color.white)
            btn_saveData.setColorFilter(color)
            txt_Save.setTextColor(color)
            btn_saveData.isEnabled = true
        }
    }

    fun ClearAllData() {
        val formatter1 = "yyyyMMdd"
        val DateFormat1 = SimpleDateFormat(formatter1, Locale.getDefault())
        val myRandom = (1..999).random().toString().padStart(3, '0')
        val date = Date()
        val yyyyMMdd = DateFormat1.format(date)
        ScanBy = userId + "_" + yyyyMMdd + "_" + myRandom

        db.clearTable(1)
        newArray.clear()
        rowCnt = 0
        scanCount = 0
        hasExplicitBoxID = false
        LotCnt = 0
        PKFlg = false
        tv_pkno!!.text = null
        tv_partno!!.text = null
        TotalQTy = 0
        tv_total_qty!!.text = TotalQTy.toString()
        TotalPickQTy = 0
        tv_ttl_pickqty!!.text = TotalPickQTy.toString()
        tv_total_lot!!.text = null
        CartonNo = ""
        CartonNo1 = ""

        buttonAllow()
        Sound("Done")

        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        val EditTextCartonNo = findViewById<EditText>(R.id.EditTextCartonNo)
        val tv_CartonNo = findViewById<TextView>(R.id.tv_CartonNo)

        EditTextCartonNo.isVisible = true
        EditTextCartonNo.isEnabled = true  // Re-enable for new carton scan
        EditTextCartonNo.text.clear()
        tv_CartonNo.text = null
        tv_CartonNo.isVisible = false
        EditTextBarcode.text.clear()
        EditTextBarcode.isEnabled = false
        EditTextCartonNo.requestFocus()
        myProgress.visibility = View.GONE
        displayPickingList()
    }

    //=======================================================================================
    fun CheckPKBarcode(barcode:String):String
    {
        var result = "X"
        if (barcode.substring(0,1) != "Z" ) {
            result = "X"
        }
        else {
            val countOfComma: Int = barcode.filter { it == ',' }.length
            // Support both >= 4 and >= 5 comma counts
            if (countOfComma >= 4) {
                result = "PK"
            }
            else {
                result = "XPK"
            }
        }
        return result
    }

    fun CheckProdBarcode(barcode:String):String
    {
        var result = "X"
        if (barcode.length < 2) {
            result = "X"
        } else if (barcode.substring(0,2) != "1T" && barcode.trimEnd().length != 56) {
            result = "X"
        }
        else {
            if (barcode.substring(0, 2) == "1T") {
                val countOfComma: Int = barcode.filter { it == ',' }.length
                // Accept both 2 and 3 comma formats
                if (countOfComma == 2 || countOfComma == 3) {
                    result = "TA"
                }
                else {
                    result = "X"
                }
            }
            else {
                result = "SC"
            }
        }
        return result
    }

    private fun displayPickingList() {
        val newCursor: Cursor? = db.getPacking()
        newArray = ArrayList<PickingList>()
        while (newCursor!!.moveToNext())
        {
            val SeqNo = newCursor.getString(0).toInt()
            val LotNo = newCursor.getString(1)
            val ReqQty = newCursor.getString(2).toInt()
            val PickQty = newCursor.getString(3).toInt()
            val Remainty = newCursor.getString(4).toInt()

            newArray.add(PickingList(SeqNo,LotNo,ReqQty,PickQty,Remainty))
        }
        recyclerView.adapter = PickingAdapter(newArray)
    }

    fun ScanCompleted()
    {
        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        EditTextBarcode.text.clear()
        EditTextBarcode.isEnabled = false
        Dialog("Information","Scan data is completed!!!",1)
    }
}