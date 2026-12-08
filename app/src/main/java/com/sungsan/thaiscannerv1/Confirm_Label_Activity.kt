package com.sungsan.thaiscannerv1

import android.annotation.SuppressLint
import android.database.Cursor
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.properties.Delegates
import java.util.*
import java.sql.PreparedStatement



class Confirm_Label_Activity : ScannerActivity() {

    private lateinit var mp: MediaPlayer
    private var dbFlg by Delegates.notNull<Boolean>()
    private lateinit var db: DBHelper
    private lateinit var SqlDB: SQLServer
    private lateinit var lotno: String
    private lateinit var partno: String
    private lateinit var qty: String
    private var scanQty: Int = 0
    private lateinit var pkgID: String
    private var newArray = ArrayList<LabelData>()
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
    private lateinit var myProgress: ProgressBar
    private var backToHomeFlg: Boolean = false
    private var mfgDataFlg: Boolean = true
    private var Scanned: Boolean = false
    private var LotCnt: Int = 0
    private lateinit var endusr_lotno: String
    private lateinit var mfgLotNo: String
    private lateinit var SeqNo: String
    private lateinit var MfgPkgID: String
    private var tv_CartonNo:TextView? = null
    private var tv_ReqNo:TextView? = null
    private var CartonNo:String = ""
    private var RequestNo:String = ""


    @RequiresApi(Build.VERSION_CODES.O)
    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_kemet_label)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        //==========================================================
        val toolTitle = findViewById<TextView>(R.id.tb_title)
        toolTitle.text = "PLP Label Confirmation"

        btn_backToHome = findViewById(R.id.btn_home)
        btn_clearData = findViewById<ImageView>(R.id.btn_cLear)
        btn_saveData = findViewById(R.id.btn_save)
        txt_Home = findViewById(R.id.txt_Home)
        txt_Clear = findViewById(R.id.txt_Clear)
        txt_Save = findViewById(R.id.txt_save)
        tv_CartonNo = findViewById(R.id.tv_CartonNo)
        tv_ReqNo = findViewById(R.id.tv_ReqNo)


        myProgress = findViewById(R.id.save_progressBar)
        myProgress.visibility = View.GONE

        //==========================================================
        db = DBHelper(this)
        SqlDB = SQLServer()
        //============================================================

        recyclerView = findViewById(R.id.rcv_label)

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

        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        var EditTextCartonNo = findViewById<EditText>(R.id.EditTextCartonNo)
        var TextCartonNo = findViewById<TextView>(R.id.tv_CartonNo)
        var lblReqNo = findViewById<TextView>(R.id.lbl_ReqNo)
        var TextReqNo = findViewById<TextView>(R.id.tv_ReqNo)
        backToHomeFlg = false

        ClearAllData()
        EditTextCartonNo.requestFocus();

        EditTextCartonNo.setOnKeyListener(View.OnKeyListener { v, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP) {
                try {
                    val myBarcode = EditTextCartonNo.text!!.trimEnd()
                    val countOfComma: Int = myBarcode.filter { it == ',' }
                        .length
                    if (countOfComma == 1) {
                        val QRData = EditTextCartonNo.text.split(",").toTypedArray()
                        CartonNo = QRData[0].toString().trim()
                        RequestNo = QRData[1].toString().trim()
                        val myRandom = (1..999).random().toString().padStart(3, '0')
                        ScanBy = userId + "_" + CartonNo + "_" + myRandom
                        ScanDate = getCurrentDateTime()

                        TextCartonNo.isVisible = true
                        TextCartonNo.text = CartonNo
                        lblReqNo.isVisible = true
                        TextReqNo.isVisible = true
                        TextReqNo.text = RequestNo
                        EditTextCartonNo.isVisible = false
                        EditTextBarcode.isEnabled = true
                        EditTextBarcode.requestFocus();
                        playScanAccepted()
                    }
                    else {
                        Dialog("ERROR!", ("Error : " + "Invalid Carton No"), 1)
                        lblReqNo.isVisible = false
                        TextReqNo.isVisible = false
                        EditTextCartonNo.isVisible = true
                        EditTextCartonNo.text!!.clear()
                        EditTextCartonNo.requestFocus();
                    }


                } catch (ex: Exception) {
                    Dialog("ERROR!", ("Error 1 " + ex.message.toString()), 1)
                    //EditTextCartonNo.isEnabled = false
                    EditTextCartonNo.text!!.clear()
                    CartonNo = ""
                    RequestNo = ""
                    lblReqNo.isVisible = false
                    TextReqNo.isVisible = false
                    EditTextBarcode.isEnabled = false
                    EditTextCartonNo.requestFocus();
                }

                return@OnKeyListener true
            }
            false
        })


        EditTextBarcode.setOnKeyListener(View.OnKeyListener { v, keyCode, event ->
            if (keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_UP) {
                try {
                    val myBarcode = EditTextBarcode.text.trimEnd()
                    if (myBarcode.length == 56) {
                        lotno = myBarcode.substring(0, 9).trim()
                        pkgID = myBarcode.substring(12, 15)
                        partno = myBarcode.substring(15, 37).trim()
                        qty = myBarcode.substring(37, 44)
                        scanQty = qty.toInt()
                        ScanDate = getCurrentDateTime()
                        SeqNo = pkgID
                        var dataArray1 = ArrayList<LabelData>()
                        val conn1 = SqlDB.SQLProdConn()
                        var saveFlg = false
                        var existFlg: Boolean = false
                        var existPLPFlg: Boolean = false

                        if (mfgDataFlg) {
                            val color: Int = ContextCompat.getColor(this, R.color.Gray500)
                            btn_saveData.setColorFilter(color)
                            txt_Save.setTextColor(color)
                            btn_saveData.isEnabled = false
                            Scanned = false

                            // Use a unique storage key per scan: pkgID + "_" + scanIndex
                            // This prevents collision when two physical labels share same lot+pkgID
                            val storedPkgID = pkgID + "_" + (LotCnt + 1).toString()
                            existFlg = db.getExistLabelData(lotno, storedPkgID)
                            if (!existFlg) {
                                if (conn1 != null) {
                                    dataArray1 = SqlDB.getLabelData(conn1, lotno)
                                    if (dataArray1.size > 0) {
                                        val Result:String = ""
                                        saveFlg = db.saveLabelData(
                                            dataArray1[0].MfgLotNo,
                                            dataArray1[0].MfgPartNo,
                                            dataArray1[0].CustPartNo,
                                            dataArray1[0].CustLotNo,
                                            scanQty,
                                            ScanDate,
                                            ScanBy,
                                            Result,
                                            pkgID = storedPkgID,
                                            plpSeqNo = ""

                                        )
                                        if (saveFlg) {
                                            mfgDataFlg = true
                                            mfgLotNo = dataArray1[0].MfgLotNo
                                            endusr_lotno = dataArray1[0].CustLotNo
                                            MfgPkgID = storedPkgID  // Use storedPkgID for update step
                                            mfgDataFlg = false
                                            playScanAccepted()
                                        }
                                        else {
                                            Dialog(
                                                "Error",
                                                "Save Fail!!!",
                                                1
                                            )
                                        }
                                    } else {
                                        Dialog(
                                            "Error",
                                            "Invalid barcode label or Not found Data!!!",
                                            1
                                        )
                                    }
                                } else {
                                    Dialog("Error", "Cannot connect database server", 1)
                                }
                            } else {
                                Dialog(
                                    "Error",
                                    "This Label already scanned",
                                    1
                                )
                            }

                        } else {
                            if (endusr_lotno == lotno) {
                                // Use the stored pkgID from PLP barcode combined with scan index for uniqueness
                                val storedPlpSeqNo = pkgID + "_" + (LotCnt + 1).toString()
                                existPLPFlg = db.getExistPLPData(storedPlpSeqNo)
                                if (!existPLPFlg) {
                                    saveFlg = db.updateLabelData(
                                        mfgLotNo,
                                        MfgPkgID,
                                        "OK",
                                        plpSeqNo = storedPlpSeqNo
                                    )
                                    if (saveFlg) {
                                        LotCnt++
                                        mfgDataFlg = true
                                        Scanned = true
                                        playScanAccepted()
                                        buttonAllow()
                                    }
                                    else {
                                        Dialog("Error","Update Fail!!!",1)
                                    }
                                }
                                else {
                                    Dialog("Error","This Label already scanned",1)
                                }
                            }
                            else {
                                Dialog("Error","Invalid Label!!!",1)
                            }

                        }
                    }
                    else
                    {
                        Dialog("Error","Invalid barcode!!!",1)
                    }

                    //===== Recyclerview =====================================
                    recyclerView.layoutManager = LinearLayoutManager(this)
                    recyclerView.setHasFixedSize(true)
                    displayData()
                    EditTextBarcode.text.clear()
                    EditTextBarcode.requestFocus()
                    buttonAllow()

                    //============================================

                } catch (ex: Exception) {
                    Dialog("ERROR!", ("Error 1 " + ex.message.toString()), 1)
                    EditTextBarcode.text.clear()
                    EditTextBarcode.requestFocus()
                }

                return@OnKeyListener true
            }
            false
        })

        //=========================================================
        btn_backToHome.setOnClickListener()
        {
            dbFlg = db.getLabelCount()
            if (dbFlg) {
                backToHomeFlg = true
                Sound("Beep")
                Dialog("Confirmation", ("Are you sure you want to exit without saving?"), 2)
            } else {
                finish()
            }
        }
        //=========================================================
        btn_clearData.setOnClickListener() {
            if (LotCnt > 0 ) {
                Sound("Error")
                Dialog("Confirmation!", "Are you sure you want to clear the data?", 3)
            } else {
                ClearAllData()
            }
        }
        //=========================================================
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
                var myArray: ArrayList<LabelData>? = null
                if (conn != null) {
                    myArray = db.getLabelData2()
                    arrSize = myArray.size
                    val TABLE_NAME: String = "TBL_CHKPLP_DATA"
                    val sql = "INSERT INTO $TABLE_NAME VALUES (?,?,?,?,?,?,?,?,?,?,?,?)"
                    conn.autoCommit = false

                    val preStatement = conn.prepareStatement(sql)
                    //====================================================
                    for (i in 0 until myArray.size) {
                        preStatement.setString(1, myArray[i].ScanBy)
                        preStatement.setString(2, myArray[i].MfgPartNo)
                        preStatement.setString(3, myArray[i].MfgLotNo)
                        preStatement.setString(4, myArray[i].CustPartNo)
                        preStatement.setString(5, myArray[i].CustLotNo)
                        preStatement.setString(6, myArray[i].PkgID)
                        preStatement.setString(7, myArray[i].PLPSeqNo)
                        preStatement.setInt(8, myArray[i].Qty)
                        preStatement.setString(9, ScanDate)
                        preStatement.setString(10, myArray[i].Result)
                        preStatement.setString(11, RequestNo)
                        preStatement.setString(12, CartonNo)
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
        val date = Date()
        val formatter = "yyyy-MM-dd HH:mm:ss"  // Fixed: mm for minutes, HH for 24-hour format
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
        if (LotCnt <= 0 || !Scanned) {
            val color: Int = ContextCompat.getColor(this, R.color.Gray500)
            //btn_clearData.setColorFilter(color)
            btn_saveData.setColorFilter(color)
            //txt_Clear.setTextColor(color)
            txt_Save.setTextColor(color)
            //btn_clearData.isEnabled = false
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
        LotCnt = 0
        rowCnt = 0
        mfgDataFlg = true
        Scanned = false
        buttonAllow()
        Sound("Done")

        val txt_clear = findViewById<TextView>(R.id.txt_Clear)
        val EditTextBarcode = findViewById<EditText>(R.id.EditTextBarcode)
        val EditTextCartonNo = findViewById<EditText>(R.id.EditTextCartonNo)
        val tv_CartonNo = findViewById<TextView>(R.id.tv_CartonNo)
        val lbl_ReqNo = findViewById<TextView>(R.id.lbl_ReqNo)
        val tv_ReqNo = findViewById<TextView>(R.id.tv_ReqNo)

        //txt_Clear.setMarginEnd(0)

        EditTextCartonNo.isVisible = true
        EditTextCartonNo.text.clear()
        CartonNo = ""
        RequestNo = ""
        tv_CartonNo.text = null
        tv_CartonNo.isVisible = false
        tv_ReqNo.text = null
        tv_ReqNo.isVisible = false
        lbl_ReqNo.isVisible = false
        EditTextBarcode.text.clear()
        EditTextBarcode.isEnabled = false
        myProgress.visibility = View.GONE
        displayData()
        EditTextCartonNo.requestFocus();

    }

    private fun displayData() {
        val cursor: Cursor? = db.getLabelData()
        val newArray = ArrayList<LabelData>()
        while (cursor!!.moveToNext()) {
            val mfg_LotNo = cursor.getString(0)
            val mfg_PartNo = cursor.getString(1)
            val cust_PartNo = cursor.getString(2)
            val cust_LotNo = cursor.getString(3)
            val Qty = cursor.getString(4).toInt()
            val ScanDate = cursor.getString(5)
            val ScanBy = cursor.getString(6)
            val Result = cursor.getString(7)
            val PkgID = cursor.getString(8)
            val PLPSeqNo = cursor.getString(9)

            newArray.add(
                LabelData(
                    mfg_LotNo,
                    mfg_PartNo,
                    cust_PartNo,
                    cust_LotNo,
                    Qty,
                    ScanDate,
                    ScanBy,
                    Result,
                    PkgID
                    ,PLPSeqNo
                )
            )
        }
        recyclerView.adapter = LabelDataAdapter(newArray)
        //Dialog("Ad","Adapter = "+PickingAdapter(newArray).itemCount.toString(),1)
    }

}