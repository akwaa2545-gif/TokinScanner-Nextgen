package com.sungsan.thaiscannerv1

data class ProductScan(
    var ScanBy:String,
    var PartNo:String,
    var LotNo:String,
    var Qty:Int,
    var PkgID:String,
    var ScanDate:String,
    var SeqNo:Int
)

