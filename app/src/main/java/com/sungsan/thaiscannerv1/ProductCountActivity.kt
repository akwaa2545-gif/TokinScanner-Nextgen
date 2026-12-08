package com.sungsan.thaiscannerv1

import android.annotation.SuppressLint
import android.database.Cursor
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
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
import java.text.NumberFormat
import kotlin.properties.Delegates
import java.text.SimpleDateFormat
import java.util.*
import java.sql.PreparedStatement

class ProductCountActivity : ScannerActivity() {
    private lateinit var mp: MediaPlayer
    private var dbFlg by Delegates.notNull<Boolean>()
    private lateinit var db: DBHelper
    private lateinit var SqlDB: SQLServer
    private lateinit var lotno: String
    private lateinit var qty: String
    private lateinit var partno: String
    private lateinit var pkgID: String
    private var newArray = ArrayList<ProductList>()
    private lateinit var recyclerView: RecyclerView
    private lateinit var btn_backToHome: ImageView
    private lateinit var btn_clearData: ImageView
    private lateinit var btn_saveData: ImageView
    private lateinit var txt_Home:TextView
    private lateinit var txt_Clear:TextView
    private lateinit var txt_Save:TextView
    private lateinit var ScanBy: String
    private lateinit var userId: String
    private lateinit var ScanDate: String
    private var rowCnt by Delegates.notNull<Int>()
    private lateinit var org_partno: String
    private lateinit var myProgress: ProgressBar
    private var backToHomeFlg: Boolean = false
    private var totalQty by Delegates.notNull<Int>()
    private lateinit var txt_totalQty:TextView

    @RequiresApi(Build.VERSION_CODES.O)
    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContentView(R.layout.activity_product_count)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        //==========================================================

        btn_backToHome = findViewById(R.id.btn_home)
        btn_clearData = findViewById<ImageView>(R.id.btn_cLear)
        btn_saveData = findViewById(R.id.btn_save)
        txt_Home = findViewById(R.id.txt_Home)
        txt_Clear = findViewById(R.id.txt_Clear)
        txt_Save = findViewById(R.id.txt_save)
        txt_totalQty = findViewById(R.id.Total_Scan_Qty)
        myProgress = findViewById(R.id.save_progressBar)
        myProgress.visibility = View.GONE
        //==========================================================
        db = DBHelper(this)
        SqlDB = SQLServer()
        //============================================================

        recyclerView = findViewById(R.id.recyclerView)

        try {
            db.clearTable(1)
            rowCnt = 0;
        } catch (ex: Exception) {
            Sound("Error")
            Dialog("ERROR!", ("Error!: Delete table fail " + ex.message.toString()), 1)
        }


        //=========================================================
        userId = intent.getStringExtra("ScanBy").toString()
        val same_PartNoFlg = intent.getBooleanExtra("same_PartNoFlg", false)
        val title = intent.getStringExtra("Title")
        val toolTitle = findViewById<TextView>(R.id.tb_title)
        toolTitle.text = title

        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        backToHomeFlg = false

        // Always keep cursor at the end so scanner input is never inserted in the middle
        EditTextBarcode.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                s?.let {
                    val len = it.length
                    if (EditTextBarcode.selectionEnd != len) {
                        EditTextBarcode.setSelection(len)
                    }
                }
            }
        })

        ClearAllData()

        EditTextBarcode.setOnKeyListener(View.OnKeyListener { v, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP) {
                try {
                    var product: String? = null
                    product = barcodeCheck(EditTextBarcode.text.toString().trimEnd())

                    if (product == "X") {
                        Dialog(
                            "ERROR!",
                            "Invalid barcode 1 " + EditTextBarcode.text!!.trimEnd().length,
                            1
                        )
                        EditTextBarcode.text!!.clear()
                        EditTextBarcode.requestFocus();
                        (return@OnKeyListener false) as Boolean
                    }

                    if (product == "TA") {
                        val countOfComma: Int = EditTextBarcode.text.toString().filter { it == ',' }
                            .length
                        val mString = EditTextBarcode.text!!.split(",").toTypedArray()

                        // Handle both formats:
                        // 2 commas: 1T{lotno},Q{qty},1P{partno}
                        // 3 commas: 1T{lotno},Q{qty},1P{partno},B{boxid}
                        lotno = mString[0].replace("1T", "").trim()
                        qty = mString[1].replace("Q", "").trim()
                        partno = mString[2].replace("1P", "").trim()

                        // Check if boxID is provided (3 commas format)
                        if (countOfComma == 3 && mString.size >= 4) {
                            pkgID = mString[3].replace("B", "").trim()
                        } else {
                            pkgID = "001"
                        }
                        // DO NOT increment totalQty here - wait until save succeeds
                    }

                    if (product == "SC") {
                        val myBarcode = EditTextBarcode.text!!.trimEnd()
                        lotno = myBarcode.substring(0, 9).trim()
                        pkgID = myBarcode.substring(12, 15)
                        partno = myBarcode.substring(15, 37).trim()
                        qty = myBarcode.substring(37, 44)
                        // DO NOT increment totalQty here - wait until save succeeds
                    }

                    // Allow duplicate scan for special barcode e.g. "1TBOX-...,Q{qty},1P{partno}"
                    val isSpecialBarcode = lotno.startsWith("BOX-")
                    dbFlg = if (isSpecialBarcode) false else db.getExistLot(lotno, pkgID)
                    if (!dbFlg) {
                        rowCnt++
                        // For special barcode, use a unique pkgID per scan to bypass DB unique constraint
                        if (isSpecialBarcode) {
                            pkgID = rowCnt.toString().padStart(3, '0')
                        }
                        if (rowCnt == 1) {
                            ScanDate = getCurrentDateTime()
                            org_partno = if (isSpecialBarcode) "" else partno
                        }

                        // Special barcode acts as a divider between different part numbers.
                        // When scanned, reset org_partno so the next regular scan can start a new part group.
                        if (isSpecialBarcode) {
                            org_partno = ""
                        }

                        if (rowCnt > 1 && same_PartNoFlg && !isSpecialBarcode) {
                            if (org_partno.isEmpty()) {
                                // First regular scan after a divider — set new group's part no
                                org_partno = partno
                            } else if (partno != org_partno) {
                                Dialog(
                                    "ERROR!",
                                    "Please scan with the same Part No : " + org_partno,
                                    1
                                )
                                EditTextBarcode.text!!.clear()
                                EditTextBarcode.requestFocus()
                                rowCnt--  // Roll back rowCnt since scan is rejected
                                return@OnKeyListener true
                            }
                        }
                        //====================================================================
                        val saveSuccess = db.saveProduct(
                            ScanBy,
                            partno,
                            lotno,
                            pkgID,
                            qty.toInt(),
                            ScanDate,
                            rowCnt
                        )
                        //====================================================================
                        if (saveSuccess) {
                            // Increment totalQty only after successful save
                            totalQty = totalQty + qty.toInt()

                            // update UI and totals only on success
                            buttonAllow()

                            //===== Recyclerview =====================================
                            recyclerView.layoutManager = LinearLayoutManager(this)
                            recyclerView.setHasFixedSize(true)
                            displayProductList()
                            txt_totalQty.text = formatIntWithCommas(totalQty)

                            EditTextBarcode.text!!.clear()
                            EditTextBarcode.requestFocus();
                            playScanAccepted()
                        } else {
                            // Insert failed (likely duplicate)
                            rowCnt--  // Roll back rowCnt
                            // No need to roll back totalQty since we never incremented it
                            Dialog("Duplicate Detected!","This scan was not saved (duplicate detected).",1)
                            EditTextBarcode.text!!.clear()
                            EditTextBarcode.requestFocus();
                        }
                    } else {
                        Dialog(
                            "ERROR!",
                            ("This Lot No " + lotno + " and BoxID " + pkgID + " already scanned!!"),
                            1
                        )
                        EditTextBarcode.text!!.clear()
                    }

                } catch (ex: Exception) {
                    Dialog("ERROR!", ("Error 1 " + ex.message.toString()), 1)
                    EditTextBarcode.text!!.clear()
                    EditTextBarcode.requestFocus();
                }

                return@OnKeyListener true
            }
            false
        })

        btn_backToHome.setOnClickListener()
        {
            dbFlg = db.getProdCount()
            if (dbFlg) {
                backToHomeFlg = true
                Sound("Beep")
                Dialog("Confirmation", ("Are you sure you want to exit without saving?"), 2)
            } else {
                finish()
            }
        }


        btn_clearData.setOnClickListener() {
            if (rowCnt > 0) {
                Sound("Beep")
                Dialog("Confirmation!", "Are you sure you want to clear the data?", 2)
            }
        }

        btn_saveData.setOnClickListener()
        {
            myProgress.visibility = View.VISIBLE
            ScanDate = getCurrentDateTime()
            var arrSize: Int = 0
            var DataCnt: Int = 0
            var MyStr: String? = null
            val color: Int = ContextCompat.getColor(this, R.color.BlueA400)
            btn_saveData.setColorFilter(color)
            var conn = SqlDB.SQLWHConn()

            try {
                var myArray: ArrayList<ProductScan>? = null
                if (conn != null) {
                    myArray = db.getProductData()
                    arrSize = myArray.size
                    val TABLE_NAME: String = "TBL_PROD_DATA"
                    val sql = "INSERT INTO $TABLE_NAME VALUES (?,?,?,?,?,?,?)"
                    conn.autoCommit = false

                    val preStatement = conn.prepareStatement(sql)
                    //====================================================
                    for (i in 0 until myArray.size) {
                        preStatement.setString(1, myArray[i].ScanBy)
                        preStatement.setString(2, myArray[i].PartNo)
                        preStatement.setString(3, myArray[i].LotNo)
                        preStatement.setString(4, myArray[i].PkgID)
                        preStatement.setInt(5, myArray[i].Qty)
                        preStatement.setString(6, ScanDate)
                        preStatement.setInt(7, myArray[i].SeqNo)
                        preStatement.addBatch()
                    }
                    //====================================================
                    DataCnt = preStatement.executeBatch().size
                    if (DataCnt != arrSize) {
                        conn.rollback()
                    } else {
                        conn.commit()
                        ClearAllData()
                        Dialog(
                            "Information",
                            "Transfer Data to Server was successful ( " + DataCnt + " )",
                            1
                        )
                    }
                    //=================================================
                } else {
                    Sound("Error")
                    MyStr = "Failed to connect to SQL Server"
                    Dialog("Error!", MyStr, 1)
                }
            } catch (ex: Exception) {
                Sound("Error")
                Dialog("ERROR!", "Error!! " + ex.message.toString(), 1)
            } finally {
                conn!!.close()
            }
            myProgress.visibility = View.GONE
        }
    }

    //=========================================================================================
    @RequiresApi(Build.VERSION_CODES.O)
    private fun getCurrentDateTime(): String {
        //val now = LocalDateTime.now()
        //val currentDateTime = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        val date = Date()
        val formatter = "yyyy-MM-dd HH:mm:ss"  // Fixed: mm for minutes, HH for 24-hour format
        val DateFormat = SimpleDateFormat(formatter, Locale.getDefault())
        val currentDateTime = DateFormat.format(date)
        return currentDateTime

    }

    private fun displayProductList() {
        val newCursor: Cursor? = db.getProduct()
        newArray = ArrayList<ProductList>()
        while (newCursor!!.moveToNext()) {
            val prod_PartNo = newCursor.getString(0)
            val prod_LotNo = newCursor.getString(1)
            val prod_Qty = newCursor.getString(2)
            val prod_PkgID = newCursor.getString(3)
            val isDivider = prod_LotNo.startsWith("BOX-")
            newArray.add(ProductList(prod_PartNo, prod_LotNo, prod_PkgID, prod_Qty, isDivider))
        }
        recyclerView.adapter = ProductAdapter(newArray)

    }

    //=========================================================================================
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
        builder.setMessage("$Message")
        builder.setTitle("$Title")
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
        val alertDialog = builder.create()
        alertDialog.show()

    }


    private fun buttonAllow() {
        if (rowCnt <= 0) {
            val color: Int = ContextCompat.getColor(this, R.color.Gray500)
            btn_clearData.setColorFilter(color)
            btn_saveData.setColorFilter(color)
            txt_Clear.setTextColor(color)
            txt_Save.setTextColor(color)
            btn_clearData.isEnabled = false
            btn_saveData.isEnabled = false
        } else {
            val color: Int = ContextCompat.getColor(this, R.color.white)
            btn_clearData.setColorFilter(color)
            btn_saveData.setColorFilter(color)
            txt_Clear.setTextColor(color)
            txt_Save.setTextColor(color)
            btn_clearData.isEnabled = true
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
        totalQty = 0
        txt_totalQty.text = formatIntWithCommas(totalQty)
        recyclerView.adapter = ProductAdapter(newArray)
        buttonAllow()
        Sound("Done")
        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        EditTextBarcode.isEnabled = true
        EditTextBarcode.text.clear()
        EditTextBarcode.requestFocus();
        myProgress.visibility = View.GONE

    }

    //=======================================================================================
    fun barcodeCheck(barcode: String): String {
        var result = "X"
        if (barcode.length < 2) {
            result = "X"
        } else if (barcode.substring(0, 2) != "1T" && barcode.trimEnd().length != 56) {
            result = "X"
        } else {
            if (barcode.substring(0, 2) == "1T") {
                val countOfComma: Int = barcode.filter { it == ',' }.length
                // Accept both 2 commas and 3 commas for TA format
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

    fun formatIntWithCommas(number: Int): String {
        // Get a NumberFormat instance for the desired locale (e.g., Locale.US for comma separators)
        val numberFormat = NumberFormat.getNumberInstance(Locale.US)
        // Format the integer
        return numberFormat.format(number)
    }
}