package ir.hesabyar.accounting

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import ir.hesabyar.accounting.data.AppDatabase
import ir.hesabyar.accounting.data.TransactionEntity
import ir.hesabyar.accounting.parser.BankSmsParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var content: LinearLayout
    private val dao by lazy { AppDatabase.get(this).transactionDao() }
    private val money = NumberFormat.getNumberInstance(Locale("fa", "IR"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        handleSharedText(intent)
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedText(intent)
        refresh()
    }

    private fun buildScreen() {
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(24))
            layoutDirection = LinearLayout.LAYOUT_DIRECTION_RTL
            textDirection = android.view.View.TEXT_DIRECTION_RTL
        }
        scroll.addView(content)
        setContentView(scroll)

        content.addView(label("حساب‌یار", 28f, true))
        content.addView(label("حسابداری شخصی هوشمند", 14f, false))
        content.addView(actionButton("فعال‌سازی دسترسی اعلان‌ها") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        content.addView(actionButton("بروزرسانی تراکنش‌های در انتظار") { refresh() })
        content.addView(label("تراکنش‌های آماده ثبت", 20f, true))
    }

    private fun handleSharedText(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
        val shared = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val parsed = BankSmsParser.parse(shared, "ورودی اشتراکی", System.currentTimeMillis())
            ?: return
        lifecycleScope.launch(Dispatchers.IO) {
            dao.insert(
                TransactionEntity(
                    bankName = parsed.bankName,
                    amountToman = parsed.amountToman,
                    type = parsed.type,
                    receivedAt = System.currentTimeMillis(),
                    rawText = parsed.rawText,
                    fingerprint = parsed.fingerprint
                )
            )
            withContext(Dispatchers.Main) { refresh() }
        }
    }

    private fun refresh() {
        lifecycleScope.launch {
            val pending = withContext(Dispatchers.IO) { dao.pending() }
            // بازسازی بخش فهرست، بدون حذف عنوان و دکمه‌ها
            while (content.childCount > 5) content.removeViewAt(5)
            if (pending.isEmpty()) {
                content.addView(label("فعلاً تراکنش تأییدنشده‌ای وجود ندارد.", 15f, false))
                return@launch
            }
            pending.forEach { item -> addPendingCard(item) }
        }
    }

    private fun addPendingCard(item: TransactionEntity) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = LinearLayout.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(0xFFF0F4F2.toInt())
        }
        card.addView(label("${item.type} · ${money.format(item.amountToman)} تومان", 18f, true))
        card.addView(label("${item.bankName} · ${java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", Locale("fa")).format(item.receivedAt)}", 13f, false))
        val note = EditText(this).apply {
            hint = "توضیحات تراکنش را بنویسید"
            textDirection = android.view.View.TEXT_DIRECTION_RTL
            gravity = Gravity.RIGHT
        }
        card.addView(note)
        card.addView(actionButton("تأیید و ثبت") {
            val noteText = note.text.toString()
            lifecycleScope.launch(Dispatchers.IO) {
                dao.register(item.id, noteText)
                withContext(Dispatchers.Main) { refresh() }
            }
        })
        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(12) }
        content.addView(card, params)
    }

    private fun actionButton(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            setOnClickListener { action() }
        }

    private fun label(text: String, size: Float, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            gravity = Gravity.RIGHT
            setPadding(0, dp(7), 0, dp(7))
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
