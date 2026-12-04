package ir.hesabyar.accounting

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import ir.hesabyar.accounting.data.AppDatabase
import ir.hesabyar.accounting.data.TransactionEntity
import ir.hesabyar.accounting.parser.BankSmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BankNotificationListener : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val text = extras.getCharSequence("android.bigText")?.toString()
            ?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence("android.text")?.toString().orEmpty()

        if (text.isBlank()) return

        // فقط اعلان‌هایی بررسی می‌شوند که محتوایشان نشانه تراکنش بانکی داشته باشد.
        val combined = "$title\n$text"
        val parsed = BankSmsParser.parse(combined, title, sbn.postTime) ?: return

        serviceScope.launch {
            val item = TransactionEntity(
                bankName = parsed.bankName,
                amountToman = parsed.amountToman,
                type = parsed.type,
                receivedAt = sbn.postTime,
                rawText = parsed.rawText,
                fingerprint = parsed.fingerprint
            )
            AppDatabase.get(applicationContext).transactionDao().insert(item)
        }
    }

    override fun onDestroy() {
        serviceScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        super.onDestroy()
    }
}
