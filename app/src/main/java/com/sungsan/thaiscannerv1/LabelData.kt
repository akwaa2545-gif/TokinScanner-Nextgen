package com.sungsan.thaiscannerv1

data class LabelData(
    var MfgLotNo:String,
    var MfgPartNo:String,
    var CustPartNo:String,
    var CustLotNo:String,
    var Qty:Int,
    var ScanDate:String,
    var ScanBy:String,
    var Result:String,
    var PkgID:String,
    val PLPSeqNo:String
)

data class  DispLabelData(
    var MfgLotNo:String,
    var MfgPartNo:String,
    var CustPartNo:String,
    var CustLotNo:String,
    var Qty:Int,
    var ScanDate:String,
    var ScanBy:String,
    var Result:String,
    var PkgID: String,
    val PLPSeqNo:String
)
