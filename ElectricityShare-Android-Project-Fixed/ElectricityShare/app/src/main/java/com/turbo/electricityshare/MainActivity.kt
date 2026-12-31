package com.turbo.electricityshare

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale

private val Red = Color(0xFFE5092A)
private val Ink = Color(0xFF17191D)
private val Muted = Color(0xFF737780)
private val Blue = Color(0xFF2587D8)
private val Green = Color(0xFF1B9B50)
private val money = NumberFormat.getIntegerInstance(Locale("en", "PK"))

 data class Bill(val id: Long = 0, val month: String, val totalBill: Long, val mainUnits: Long,
                 val s1Prev: Long, val s1Current: Long, val s2Prev: Long, val s2Current: Long) {
    val s1Use get() = (s1Current - s1Prev).coerceAtLeast(0)
    val s2Use get() = (s2Current - s2Prev).coerceAtLeast(0)
    val combined get() = s1Use + s2Use
    val s1Share get() = if (combined == 0L) 0.5 else s1Use.toDouble() / combined
    val s2Share get() = 1.0 - s1Share
    val s1Units get() = if (combined == 0L) mainUnits / 2 else (mainUnits * s1Share).toLong()
    val s2Units get() = mainUnits - s1Units
    val s1Amount get() = if (combined == 0L) totalBill / 2 else (totalBill * s1Share).toLong()
    val s2Amount get() = totalBill - s1Amount
 }

class BillDb(ctx: Context) : SQLiteOpenHelper(ctx, "electricity_share.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE bills(id INTEGER PRIMARY KEY AUTOINCREMENT, month TEXT UNIQUE NOT NULL, totalBill INTEGER NOT NULL, mainUnits INTEGER NOT NULL, s1Prev INTEGER NOT NULL, s1Current INTEGER NOT NULL, s2Prev INTEGER NOT NULL, s2Current INTEGER NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun all(): List<Bill> {
        val out = mutableListOf<Bill>()
        readableDatabase.rawQuery("SELECT * FROM bills ORDER BY month DESC", null).use { c ->
            while (c.moveToNext()) out += Bill(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3), c.getLong(4), c.getLong(5), c.getLong(6), c.getLong(7))
        }
        return out
    }
    fun get(month: String): Bill? = all().firstOrNull { it.month == month }
    fun save(b: Bill) {
        val v = ContentValues().apply { put("month",b.month); put("totalBill",b.totalBill); put("mainUnits",b.mainUnits); put("s1Prev",b.s1Prev); put("s1Current",b.s1Current); put("s2Prev",b.s2Prev); put("s2Current",b.s2Current) }
        writableDatabase.insertWithOnConflict("bills", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun delete(month: String) { writableDatabase.delete("bills", "month=?", arrayOf(month)); reflow() }
    fun reflow() {
        val rows = all().sortedBy { it.month }
        var last1: Long? = null; var last2: Long? = null
        rows.forEachIndexed { index, b ->
            if (index > 0 && last1 != null && last2 != null) {
                val v = ContentValues().apply { put("s1Prev", last1); put("s2Prev", last2) }
                writableDatabase.update("bills", v, "month=?", arrayOf(b.month))
            }
            last1 = b.s1Current; last2 = b.s2Current
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        val db = BillDb(this)
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        setContent { ElectricityApp(db, prefs, this) }
    }
}

@Composable fun ElectricityApp(db: BillDb, prefs: android.content.SharedPreferences, context: Context) {
    var page by remember { mutableStateOf("entry") }
    var refresh by remember { mutableIntStateOf(0) }
    var shop1 by remember { mutableStateOf(prefs.getString("shop1", "Shop 1") ?: "Shop 1") }
    var shop2 by remember { mutableStateOf(prefs.getString("shop2", "Shop 2") ?: "Shop 2") }
    val history = remember(refresh) { db.all() }
    val latest = history.maxByOrNull { it.month }
    var month by remember { mutableStateOf("2026-12") }
    var total by remember { mutableStateOf("") }
    var mainUnits by remember { mutableStateOf("") }
    var s1Prev by remember { mutableStateOf("") }
    var s1Current by remember { mutableStateOf("") }
    var s2Prev by remember { mutableStateOf("") }
    var s2Current by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val existing = remember(month, refresh) { db.get(month) }
    LaunchedEffect(month, refresh) {
        val b = db.get(month)
        if (b != null) { total=b.totalBill.toString(); mainUnits=b.mainUnits.toString(); s1Prev=b.s1Prev.toString(); s1Current=b.s1Current.toString(); s2Prev=b.s2Prev.toString(); s2Current=b.s2Current.toString(); editing=true }
        else {
            total=""; mainUnits=""
            val prev = db.all().filter { it.month < month }.maxByOrNull { it.month }
            s1Prev = prev?.s1Current?.toString() ?: ""; s2Prev = prev?.s2Current?.toString() ?: ""
            s1Current=""; s2Current=""; editing=false
        }
    }
    MaterialTheme(colorScheme = lightColorScheme(primary=Red, background=Color(0xFFF5F6F8), surface=Color.White)) {
        Scaffold(topBar={ TopAppBarSimple(page) { page=it } }, bottomBar={
            NavigationBar(containerColor=Color.White) {
                NavigationBarItem(selected=page=="entry", onClick={page="entry"}, icon={Icon(Icons.Default.Bolt,null)}, label={Text("Bill Entry")})
                NavigationBarItem(selected=page=="history", onClick={page="history"}, icon={Icon(Icons.Default.History,null)}, label={Text("History")})
                NavigationBarItem(selected=page=="settings", onClick={page="settings"}, icon={Icon(Icons.Default.Settings,null)}, label={Text("Shops")})
            }
        }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
                when(page) {
                    "entry" -> {
                        Text("Monthly meter readings", fontSize=22.sp, fontWeight=FontWeight.Bold, color=Ink)
                        Text("Previous readings are carried forward automatically.", color=Muted, fontSize=13.sp)
                        Field("Billing month (YYYY-MM)", month) { month=it.trim() }
                        Field("Main meter total bill (Rs.)", total, true) { total=it }
                        Field("Main meter total units", mainUnits, true) { mainUnits=it }
                        MeterCard(shop1, s1Prev, s1Current, {s1Prev=it}, {s1Current=it}, Blue, history.any { it.month < month })
                        MeterCard(shop2, s2Prev, s2Current, {s2Prev=it}, {s2Current=it}, Green, history.any { it.month < month })
                        Button(onClick={
                            val nums=listOf(total,mainUnits,s1Prev,s1Current,s2Prev,s2Current).map { it.toLongOrNull() }
                            if (!month.matches(Regex("\\d{4}-(0[1-9]|1[0-2])")) || nums.any { it==null } || nums.any { it!! < 0 } || nums[3]!! < nums[2]!! || nums[5]!! < nums[4]!!) message="Month must be YYYY-MM (01-12). Check readings; current cannot be lower than previous."
                            else { db.save(Bill(month=month,totalBill=nums[0]!!,mainUnits=nums[1]!!,s1Prev=nums[2]!!,s1Current=nums[3]!!,s2Prev=nums[4]!!,s2Current=nums[5]!!)); db.reflow(); refresh++; message="Bill saved. Report is ready below." }
                        }, modifier=Modifier.fillMaxWidth(), colors=ButtonDefaults.buttonColors(containerColor=Red)) { Text(if(editing) "Update Bill" else "Save Monthly Bill") }
                        if (editing) OutlinedButton(onClick={confirmDelete=true}, modifier=Modifier.fillMaxWidth()) { Text("Delete this month's record", color=Red) }
                        if(message.isNotBlank()) Text(message, color=Red, fontSize=13.sp)
                        val preview = runCatching { Bill(month=month,totalBill=total.toLong(),mainUnits=mainUnits.toLong(),s1Prev=s1Prev.toLong(),s1Current=s1Current.toLong(),s2Prev=s2Prev.toLong(),s2Current=s2Current.toLong()) }.getOrNull()
                        if(preview!=null) ReportCard(preview,shop1,shop2) { exportPdf(context, preview, shop1, shop2) }
                    }
                    "history" -> {
                        Text("Monthly history", fontSize=22.sp, fontWeight=FontWeight.Bold, color=Ink)
                        if(history.isEmpty()) Text("No saved bills yet.", color=Muted)
                        history.forEach { b ->
                            Card(shape=RoundedCornerShape(16.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
                                Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                    Text(b.month, fontWeight=FontWeight.Bold, fontSize=18.sp)
                                    Text("Total: Rs. ${money.format(b.totalBill)}  •  ${money.format(b.mainUnits)} units", color=Muted)
                                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick={month=b.month; page="entry"}) { Text("Edit") }
                                        OutlinedButton(onClick={db.delete(b.month); refresh++}) { Text("Delete") }
                                        Button(onClick={ exportPdf(context,b,shop1,shop2) }, colors=ButtonDefaults.buttonColors(containerColor=Red)) { Text("PDF") }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text("Shop settings", fontSize=22.sp, fontWeight=FontWeight.Bold, color=Ink)
                        Text("Change shop names anytime. Saved monthly records will remain intact.", color=Muted)
                        Field("Shop 1 name", shop1) { shop1=it }
                        Field("Shop 2 name", shop2) { shop2=it }
                        Button(onClick={prefs.edit().putString("shop1",shop1).putString("shop2",shop2).apply(); message="Shop names saved."}, modifier=Modifier.fillMaxWidth(), colors=ButtonDefaults.buttonColors(containerColor=Red)) { Text("Save Shop Names") }
                        if(message.isNotBlank()) Text(message,color=Green)
                    }
                }
            }
        }
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest={confirmDelete=false},
                title={Text("Delete monthly record?")},
                text={Text("${month} ka bill aur readings delete ho jayengi. Baad ke months ki previous readings dobara calculate hongi.")},
                confirmButton={TextButton(onClick={db.delete(month); confirmDelete=false; refresh++; message="Record deleted. You can enter the readings again."; total=""; mainUnits=""; s1Current=""; s2Current=""; editing=false}) { Text("Delete", color=Red) }},
                dismissButton={TextButton(onClick={confirmDelete=false}) { Text("Cancel") }}
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TopAppBarSimple(page:String, go:(String)->Unit) {
    TopAppBar(title={ Text("Electricity Share", color=Color.White, fontWeight=FontWeight.Bold) }, navigationIcon={Icon(Icons.Default.Bolt,null,tint=Color.White)}, colors=TopAppBarDefaults.topAppBarColors(containerColor=Red))
}

@Composable fun Field(label:String, value:String, numeric:Boolean=false, readOnly:Boolean=false, change:(String)->Unit) {
    OutlinedTextField(value=value,onValueChange=change,label={Text(label)}, modifier=Modifier.fillMaxWidth(), singleLine=true, readOnly=readOnly,
        keyboardOptions=KeyboardOptions(keyboardType=if(numeric) KeyboardType.Number else KeyboardType.Text), shape=RoundedCornerShape(12.dp))
}

@Composable fun MeterCard(name:String, prev:String, current:String, onPrev:(String)->Unit, onCurrent:(String)->Unit, accent:Color, readOnly:Boolean) {
    Card(shape=RoundedCornerShape(16.dp), colors=CardDefaults.cardColors(containerColor=Color.White)) {
        Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(name, fontWeight=FontWeight.Bold, color=accent, fontSize=18.sp)
            Field("Previous reading (auto)", prev, numeric=true, readOnly=readOnly, change=onPrev)
            Field("Current reading", current, numeric=true, change=onCurrent)
        }
    }
}

@Composable fun ReportCard(b:Bill, shop1:String, shop2:String, onPdf:()->Unit) {
    Card(shape=RoundedCornerShape(18.dp), colors=CardDefaults.cardColors(containerColor=Color.White), elevation=CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween, modifier=Modifier.fillMaxWidth()) {
                Column { Text("Electricity Bill",fontSize=21.sp,fontWeight=FontWeight.ExtraBold,color=Ink); Text("Monthly Distribution",color=Muted,fontSize=12.sp) }
                Text(b.month,color=Ink,fontWeight=FontWeight.SemiBold)
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFFFFEEF1),RoundedCornerShape(14.dp)).padding(14.dp), horizontalArrangement=Arrangement.SpaceBetween) {
                Column { Text("Total Bill",color=Muted); Text("Rs. ${money.format(b.totalBill)}",fontSize=22.sp,fontWeight=FontWeight.Bold,color=Red) }
                Column(horizontalAlignment=Alignment.End) { Text("Total Units",color=Muted); Text(money.format(b.mainUnits),fontSize=22.sp,fontWeight=FontWeight.Bold,color=Ink) }
            }
            ShopReport(shop1,b.s1Amount,b.s1Units,Blue)
            ShopReport(shop2,b.s2Amount,b.s2Units,Green)
            Button(onClick=onPdf,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Red)) { Icon(Icons.Default.PictureAsPdf,null); Spacer(Modifier.width(8.dp)); Text("Save / Share PDF") }
        }
    }
}

@Composable fun ShopReport(name:String, amount:Long, units:Long, accent:Color) {
    Row(Modifier.fillMaxWidth().background(Color(0xFFF9FAFB),RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(name,fontWeight=FontWeight.Bold,color=Ink); Text("Bill Share",color=Muted,fontSize=12.sp); Text("Rs. ${money.format(amount)}",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Red) }
        Column(horizontalAlignment=Alignment.End) { Text("Units",color=Muted,fontSize=12.sp); Text(money.format(units),fontSize=21.sp,fontWeight=FontWeight.Bold,color=Ink) }
    }
}

fun exportPdf(ctx:Context,b:Bill,shop1:String,shop2:String) {
    val pdf=PdfDocument(); val page=pdf.startPage(PdfDocument.PageInfo.Builder(595,842,1).create()); val c=page.canvas
    val p=Paint(Paint.ANTI_ALIAS_FLAG); p.color=android.graphics.Color.BLACK; p.textSize=25f; p.typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD); c.drawText("Electricity Bill Summary",40f,60f,p)
    p.textSize=14f;p.typeface=android.graphics.Typeface.DEFAULT;p.color=android.graphics.Color.GRAY;c.drawText("Monthly Distribution  •  ${b.month}",40f,86f,p)
    p.color=android.graphics.Color.rgb(229,9,42);c.drawRect(40f,105f,555f,109f,p)
    p.color=android.graphics.Color.DKGRAY;p.textSize=18f;c.drawText("Total Bill",50f,155f,p);c.drawText("Total Units",350f,155f,p)
    p.color=android.graphics.Color.rgb(229,9,42);p.textSize=28f;p.typeface=android.graphics.Typeface.DEFAULT_BOLD;c.drawText("Rs. ${money.format(b.totalBill)}",50f,195f,p)
    p.color=android.graphics.Color.BLACK;c.drawText(money.format(b.mainUnits),350f,195f,p)
    fun shop(y:Float,name:String,amount:Long,units:Long,accent:Int) { p.color=accent;c.drawRoundRect(40f,y,555f,y+150f,18f,18f,p);p.color=android.graphics.Color.WHITE;c.drawRoundRect(46f,y+6f,549f,y+144f,14f,14f,p);p.color=android.graphics.Color.DKGRAY;p.textSize=20f;p.typeface=android.graphics.Typeface.DEFAULT_BOLD;c.drawText(name,65f,y+45f,p);p.textSize=14f;p.typeface=android.graphics.Typeface.DEFAULT;c.drawText("Bill Share",65f,y+78f,p);p.color=android.graphics.Color.rgb(229,9,42);p.textSize=24f;p.typeface=android.graphics.Typeface.DEFAULT_BOLD;c.drawText("Rs. ${money.format(amount)}",65f,y+115f,p);p.color=android.graphics.Color.DKGRAY;p.textSize=14f;c.drawText("Units",405f,y+78f,p);p.textSize=25f;p.typeface=android.graphics.Typeface.DEFAULT_BOLD;c.drawText(money.format(units),405f,y+115f,p) }
    shop(245f,shop1,b.s1Amount,b.s1Units,android.graphics.Color.rgb(37,135,216));shop(420f,shop2,b.s2Amount,b.s2Units,android.graphics.Color.rgb(27,155,80))
    pdf.finishPage(page); val dir=File(ctx.getExternalFilesDir(null),"Bills");dir.mkdirs();val file=File(dir,"Electricity-${b.month}.pdf");pdf.writeTo(FileOutputStream(file));pdf.close()
    val uri=androidx.core.content.FileProvider.getUriForFile(ctx,ctx.packageName+".provider",file)
    val intent=Intent(Intent.ACTION_SEND).apply{type="application/pdf";putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
    ctx.startActivity(Intent.createChooser(intent,"Share electricity bill"))
}
