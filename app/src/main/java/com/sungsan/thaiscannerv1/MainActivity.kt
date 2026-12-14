package com.sungsan.thaiscannerv1

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.ProgressBar
import android.widget.RadioGroup
import androidx.activity.enableEdgeToEdge
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat


class MainActivity : ScannerActivity() {
    private var startupIntro: StartupIntro? = null

    var cardView_inventory: CardView? = null
    var cardView_Exit: CardView? = null
    var cardView_Picking: CardView? = null
    var cardView_Packing: CardView? = null
    var cardView_Label: CardView? = null
    var cardView_Mat: CardView? = null
    var ScanBy:String? = null
    var radioGrp: RadioGroup? = null
    var same_PartNo_Only: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        try {
            //==========================================================
            var myDB = DBHelper(applicationContext)
            myDB.writableDatabase

            //=========================================================
            radioGrp = findViewById(R.id.radioGrp)
            cardView_inventory = findViewById(R.id.cardView_inventory)
            cardView_Exit = findViewById(R.id.cardView_Exit)
            cardView_Picking = findViewById(R.id.cardView_Picking)
            cardView_Packing = findViewById(R.id.cardView_Packing)
            cardView_Mat = findViewById(R.id.cardView_Mat)
            cardView_Label = findViewById(R.id.cardView_Label)
            ScanBy = null

            //=================================================================

            radioGrp!!.setOnCheckedChangeListener { radioGroup, checkedId ->
                if (checkedId == R.id.rdo_prod) {
                    ScanBy = "PD"
                } else if (checkedId == R.id.rdo_qa) {
                    ScanBy = "QA"
                } else if (checkedId == R.id.rdo_warehouse) {
                    ScanBy = "WH"
                } else {
                    ScanBy = "IT"
                }
            }
            //=================================================================
            cardView_inventory!!.setOnClickListener {
                if (ScanBy != null) {
                    Check_Opt()
                    val intent = Intent(this, ProductCountActivity::class.java)
                    intent.putExtra("ScanBy", ScanBy)
                    intent.putExtra("same_PartNoFlg", same_PartNo_Only)
                    intent.putExtra("Title","Product Counting")
                    startActivity(intent)
                } else {
                    Dialog("Error","Please select using location")
                }
            }
            //=================================================================
            cardView_Exit!!.setOnClickListener {
                finishAndRemoveTask()
            }
            //=================================================================
            cardView_Picking!!.setOnClickListener {
                if (ScanBy != null) {
                    Check_Opt()
                    val intent = Intent(this, FG_Picking::class.java)
                    intent.putExtra("ScanBy", ScanBy)
                    intent.putExtra("same_PartNoFlg", same_PartNo_Only)
                    startActivity(intent)
                } else {
                    Dialog("Error","Please select using location")
                }
            }
            //=================================================================
            //=================================================================
            cardView_Packing!!.setOnClickListener {
                if (ScanBy != null) {
                    Check_Opt()
                    val intent = Intent(this, PackingActivity::class.java)
                    intent.putExtra("ScanBy", ScanBy)
                    intent.putExtra("same_PartNoFlg", same_PartNo_Only)
                    startActivity(intent)
                } else {
                    Dialog("Error","Please select using location")
                }
            }
            //=================================================================
            cardView_Mat!!.setOnClickListener {
                if (ScanBy != null) {
                    Check_Opt()
                    val intent = Intent(this, ProductCountActivity::class.java)
                    intent.putExtra("ScanBy", "M-"+ScanBy)
                    intent.putExtra("same_PartNoFlg", same_PartNo_Only)
                    intent.putExtra("Title","Anode Material")
                    startActivity(intent)
                } else {
                    Dialog("Error","Please select using location")
                }
            }
            //=================================================================
            cardView_Label!!.setOnClickListener {
                if (ScanBy != null) {
                    Check_Opt()
                    val intent = Intent(this, Confirm_Label_Activity::class.java)
                    intent.putExtra("ScanBy", ScanBy)
                    intent.putExtra("same_PartNoFlg", same_PartNo_Only)
                    startActivity(intent)
                } else {
                    Dialog("Error","Please select using location")
                }
            }
            //=================================================================
            WorkbenchUi.bind(this)
            if (shouldShowStartupIntro(savedInstanceState != null, isTaskRoot, startupMotionEnabled(this))) {
                startupIntro = StartupIntro(this).also { it.show() }
            }
        }
        catch (ex:Exception){
            Dialog("Error","Error!! "+ex.message)
        }


    }
    override fun onPause() {
        startupIntro?.dismiss()
        startupIntro = null
        super.onPause()
    }

    //=================================================================
    private fun Check_Opt() {
        val cb_SamePartNo = findViewById<CheckBox>(R.id.cb_SamePartNo)
        if (cb_SamePartNo.isChecked()) {
            same_PartNo_Only = true
        } else {
            same_PartNo_Only = false
        }
    }
    //=================================================================

    private fun Dialog(Title:String, Message: String) {
        val notice = ScannerNotice(this, Title, Message, scannerNoticeTone(Title))
        val builder = notice.builder
        builder.setNegativeButton("OK") { dialog, which ->
            dialog.cancel()
        }
        notice.show()
    }


}