package ua.komunalka.app

import android.app.*
import android.os.Bundle
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private val blue = Color.rgb(37, 99, 235)
    private val ink = Color.rgb(25, 39, 66)
    private val muted = Color.rgb(112, 128, 151)
    private val bg = Color.rgb(243, 247, 255)
    private val prefs by lazy { getSharedPreferences("komunalka_data", MODE_PRIVATE) }
    private var address = 0
    private var night = true
    private val services = arrayOf("Світло день","Світло ніч","Вода","Газ")
    private val fixedServices = arrayOf("Доставка води","Доставка газу","Мусор","Домофон","ОСББ","Інтернет")
    private val icons = arrayOf("☀️","🌙","💧","🔥")
    private val fields = mutableMapOf<String, EditText>()
    private val tariffs = mutableMapOf<String, EditText>()
    private lateinit var monthName: EditText
    private lateinit var content: LinearLayout
    private var editingIndex: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); showHome() }

    private fun rounded(color:Int, radius:Float=22f): GradientDrawable = GradientDrawable().apply { setColor(color); cornerRadius=radius }
    private fun text(s:String, size:Float, color:Int=ink, bold:Boolean=false): TextView = TextView(this).apply {
        text=s; textSize=size; setTextColor(color); if(bold) setTypeface(null,Typeface.BOLD)
    }
    private fun pad(v:Int)= (v*resources.displayMetrics.density).toInt()
    private fun card(): LinearLayout = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=rounded(Color.WHITE); setPadding(pad(16),pad(16),pad(16),pad(16)) }
    private fun button(label:String, action:()->Unit): Button = Button(this).apply {
        text=label; textSize=16f; setTextColor(Color.WHITE); isAllCaps=false
        background=rounded(blue, pad(16).toFloat()); setPadding(pad(12),pad(10),pad(12),pad(10))
        setOnClickListener { action() }
    }
    private fun showHome() {
        fields.clear(); tariffs.clear()
        val scroll=ScrollView(this); content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(pad(18),pad(18),pad(18),pad(24)) }
        scroll.addView(content); setContentView(scroll)
        val head=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val title=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; addView(text("Комуналка",28f,ink,true)); addView(text("Щомісячний облік платежів",13f,muted)) }
        head.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        val addressControls=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.END }
        val addressBtn=TextView(this).apply { text="⌂  ${prefs.getString("address_name_$address","Адрес ${address+1}")}  ▾"; textSize=14f; setTextColor(blue); background=rounded(Color.WHITE); setPadding(pad(12),pad(10),pad(12),pad(10)); setOnClickListener { address=(address+1)%2; showHome() } }
        val editAddressBtn=TextView(this).apply { text="✎ Редагувати адресу"; textSize=12f; setTextColor(blue); setPadding(pad(4),pad(6),pad(4),pad(2)); setOnClickListener {
            val edit=EditText(this@MainActivity).apply { setText(prefs.getString("address_name_$address","Адрес ${address+1}")); hint="Назва адреси" }
            AlertDialog.Builder(this@MainActivity).setTitle("Назва адреси").setView(edit).setPositiveButton("Зберегти") { _,_-> prefs.edit().putString("address_name_$address",edit.text.toString().trim().ifEmpty { "Адрес ${address+1}" }).apply(); showHome() }.setNegativeButton("Скасувати",null).show()
        } }
        addressControls.addView(addressBtn); addressControls.addView(editAddressBtn)
        head.addView(addressControls); content.addView(head)
        val summary=card(); summary.setBackgroundColor(Color.TRANSPARENT); summary.background=rounded(Color.rgb(226,237,255))
        summary.addView(text("Поточний місяць",14f,muted)); monthName=EditText(this).apply { setText(SimpleDateFormat("MMMM yyyy",Locale("uk")).format(Date())); textSize=21f; setTextColor(ink); setTypeface(null,Typeface.BOLD); background=null; hint="Наприклад, липень 2026" }
        summary.addView(monthName); content.addView(summary, margins(0,18,0,12))
        content.addView(text("Показання лічильників та послуги",18f,ink,true),margins(0,6,0,10))
        services.forEachIndexed { i, service ->
            val row=card()
            val top=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
            val ico=TextView(this).apply { text=icons[i]; textSize=22f; gravity=Gravity.CENTER; background=rounded(Color.rgb(238,244,255),pad(14).toFloat()); setPadding(pad(8),pad(8),pad(8),pad(8)) }
            top.addView(ico)
            val name=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(pad(12),0,0,0); addView(text(service,16f,ink,true)); addView(text("Поточне показання лічильника",12f,muted)) }
            top.addView(name,LinearLayout.LayoutParams(0,-2,1f))
            if(i==1) { val sw=Switch(this).apply { isChecked=night; text="ніч"; textSize=12f; setOnCheckedChangeListener { _,v->night=v } }; top.addView(sw) }
            row.addView(top)
            val input=EditText(this).apply { hint="Введіть показання"; inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; textSize=16f; setTextColor(ink); background=rounded(Color.rgb(246,249,255),pad(12).toFloat()); setPadding(pad(12),pad(12),pad(12),pad(12)) }
            fields[service]=input; row.addView(input,margins(0,12,0,0))
            content.addView(row,margins(0,0,0,10))
        }
        content.addView(button("🧮  Розрахувати") { calculateAndShow() },margins(0,10,0,8))
        content.addView(button("💙  Зберегти місяць") { saveMonth() },margins(0,0,0,8))
        val secondary=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        secondary.addView(button("Історія") { history() },LinearLayout.LayoutParams(0,-2,1f))
        secondary.addView(button("Тарифи") { tariffScreen() },LinearLayout.LayoutParams(0,-2,1f).apply { leftMargin=pad(8) })
        content.addView(secondary)
        content.addView(button("Резервна копія / відновлення") { backupMenu() },margins(0,10,0,0))
    }
    private fun margins(l:Int,t:Int,r:Int,b:Int)=LinearLayout.LayoutParams(-1,-2).apply { setMargins(pad(l),pad(t),pad(r),pad(b)) }
    private fun lastSavedValues(): JSONObject {
        val arr=JSONArray(prefs.getString("history_$address","[]"))
        return if(arr.length()>0) arr.getJSONObject(arr.length()-1).optJSONObject("values")?:JSONObject() else JSONObject()
    }
    private fun calculationText(values: JSONObject, previous: JSONObject, month: String): String {
        val lines=StringBuilder("МІСЯЦЬ: $month\nАДРЕСА: ${prefs.getString("address_name_$address","Адрес ${address+1}")}\n\nПОКАЗНИКИ ЛІЧИЛЬНИКІВ\n")
        var total=0.0
        services.forEach { service ->
            val current=values.optString(service,"").replace(",",".").toDoubleOrNull()?:0.0
            val old=previous.optString(service,"0").replace(",",".").toDoubleOrNull()?:0.0
            val usage=(current-old).coerceAtLeast(0.0)
            val rate=prefs.getString("tariff_${address}_$service","0")?.replace(",",".")?.toDoubleOrNull()?:0.0
            val sum=usage*rate; total+=sum
            lines.append("$service\n")
            lines.append("  Було: $old   Стало: $current\n")
            lines.append("  Споживання: $usage × тариф $rate = ${"%.2f".format(Locale.US,sum)} грн\n\n")
        }
        lines.append("ФІКСОВАНІ ПОСЛУГИ\n")
        fixedServices.forEach { service ->
            val rate=prefs.getString("tariff_${address}_$service","0")?.replace(",",".")?.toDoubleOrNull()?:0.0
            total+=rate
            lines.append("$service — ${"%.2f".format(Locale.US,rate)} грн\n")
        }
        lines.append("\n────────────────────\nЗАГАЛЬНА СУМА: ${"%.2f".format(Locale.US,total)} грн")
        return lines.toString()
    }
    private fun calculateAndShow() {
        val values=JSONObject(); fields.forEach { (k,v)-> values.put(k,v.text.toString()) }
        val report=calculationText(values,lastSavedValues(),monthName.text.toString())
        AlertDialog.Builder(this).setTitle("Розрахунок комунальних послуг").setMessage(report)
            .setPositiveButton("Зрозуміло",null).show()
    }
    private fun saveMonth() {
        val key="history_$address"; val arr=JSONArray(prefs.getString(key,"[]"))
        val obj=JSONObject(); obj.put("month",monthName.text.toString()); obj.put("night",night)
        val vals=JSONObject(); fields.forEach { (k,v)-> vals.put(k,v.text.toString()) }; obj.put("values",vals)
        val previous=if(editingIndex>=0 && editingIndex<arr.length()) arr.getJSONObject(editingIndex).optJSONObject("values")?:JSONObject() else lastSavedValues()
        obj.put("calculation",calculationText(vals,previous,monthName.text.toString()))
        // Один записанный месяц — одна запись. Повторное сохранение обновляет её.
        var existingIndex = editingIndex
        if(existingIndex < 0) {
            for(i in 0 until arr.length()) {
                if(arr.getJSONObject(i).optString("month").trim().equals(monthName.text.toString().trim(), ignoreCase=true)) {
                    existingIndex=i
                    break
                }
            }
        }
        if(existingIndex>=0 && existingIndex<arr.length()) arr.put(existingIndex,obj) else arr.put(obj)
        prefs.edit().putString(key,arr.toString()).apply()
        editingIndex=-1
        Toast.makeText(this,"Месяц сохранён",Toast.LENGTH_LONG).show()
        fields.values.forEach { it.setText("") }
    }
    private fun history() {
        val arr=JSONArray(prefs.getString("history_$address","[]")); val names=ArrayList<String>()
        for(i in 0 until arr.length()) names.add(arr.getJSONObject(i).optString("month","Месяц"))
        AlertDialog.Builder(this).setTitle("История платежей").setItems(names.toTypedArray()) { _,which ->
            val o=arr.getJSONObject(which); val vals=o.optJSONObject("values")?:JSONObject()
            val previous=if(which>0) arr.getJSONObject(which-1).optJSONObject("values")?:JSONObject() else JSONObject()
            val details=calculationText(vals,previous,o.optString("month"))
            AlertDialog.Builder(this).setTitle(o.optString("month")).setMessage(details)
                .setPositiveButton("Редактировать") { _,_->
                    editingIndex=which; monthName.setText(o.optString("month"))
                    fields.forEach { (k,v)->v.setText(vals.optString(k,"")) }
                    Toast.makeText(this,"Измените показания и нажмите Рассчитать, затем Сохранить месяц",Toast.LENGTH_LONG).show()
                }.setNegativeButton("Закрыть",null).show()
        }.setNegativeButton("Закрыть",null).show()
    }
    private fun tariffScreen() {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(pad(20),pad(12),pad(20),pad(4)) }
        (services + fixedServices).forEach { s ->
            val e=EditText(this).apply {
                hint="$s — тариф / ціна"
                inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                setText(prefs.getString("tariff_${address}_$s",""))
            }
            tariffs[s]=e
            box.addView(e)
        }
        AlertDialog.Builder(this).setTitle("Тарифи • адреса ${address+1}").setView(ScrollView(this).apply { addView(box) }).setPositiveButton("Зберегти") { _,_->tariffs.forEach{(k,v)->prefs.edit().putString("tariff_${address}_$k",v.text.toString()).apply()}; Toast.makeText(this,"Тарифи збережено",Toast.LENGTH_SHORT).show() }.setNegativeButton("Скасувати",null).show()
    }
    private fun backupMenu() {
        AlertDialog.Builder(this).setTitle("Резервна копія").setItems(arrayOf("Експорт JSON","Імпорт JSON")) { _,which -> if(which==0) exportBackup() else importBackup() }.show()
    }
    private fun exportBackup() {
        val data=JSONObject(); data.put("address1",prefs.getString("history_0","[]")); data.put("address2",prefs.getString("history_1","[]"))
        val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { type="application/json"; addCategory(Intent.CATEGORY_OPENABLE); putExtra(Intent.EXTRA_TITLE,"komunalka-backup.json") }
        pendingBackup=data.toString(); startActivityForResult(i,10)
    }
    private var pendingBackup=""
    private fun importBackup() {
        val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="application/json"; addCategory(Intent.CATEGORY_OPENABLE) }; startActivityForResult(i,11)
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) { super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK||data?.data==null)return
        try { if(requestCode==10) contentResolver.openOutputStream(data.data!!)?.use{it.write(pendingBackup.toByteArray())}
            else if(requestCode==11) contentResolver.openInputStream(data.data!!)?.bufferedReader()?.use { val o=JSONObject(it.readText()); prefs.edit().putString("history_0",o.optString("address1","[]")).putString("history_1",o.optString("address2","[]")).apply(); Toast.makeText(this,"Копію відновлено",Toast.LENGTH_LONG).show() }
        } catch(e:Exception){Toast.makeText(this,"Помилка роботи з файлом",Toast.LENGTH_LONG).show()}
    }
}
