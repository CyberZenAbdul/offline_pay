package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OfflinePayDatabase
import com.example.data.local.PaymentMethod
import com.example.data.local.PaymentStatus
import com.example.data.local.TransactionRepository
import com.example.domain.BankSmsParser
import com.example.domain.SmsPaymentOutcome
import com.example.domain.UpiUriParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var database: OfflinePayDatabase
    private lateinit var repository: TransactionRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OfflinePayDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TransactionRepository(database.transactionDao())
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun `app name matches OfflinePay`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("OfflinePay", context.getString(R.string.app_name))
    }

    @Test
    fun `upi uri parser parses dynamic and static QR payloads`() {
        val dynamicQr = "upi://pay?pa=sharma.stores@okaxis&pn=Sharma%20Stores&am=450.00&cu=INR&tn=Groceries&tr=INV405"
        val parsed = UpiUriParser.parse(dynamicQr)
        assertNotNull(parsed)
        assertEquals("sharma.stores@okaxis", parsed!!.payeeAddress)
        assertEquals("Sharma Stores", parsed.payeeName)
        assertEquals("450", parsed.amountInr)
        assertEquals("Groceries", parsed.note)
        assertTrue(parsed.isAmountLocked)

        val staticQr = "upi://pay?pa=tea.stall@ybl&pn=Raju%20Chai&cu=INR"
        val staticParsed = UpiUriParser.parse(staticQr)
        assertNotNull(staticParsed)
        assertEquals("tea.stall@ybl", staticParsed!!.payeeAddress)
        assertEquals("Raju Chai", staticParsed.payeeName)
        assertNull(staticParsed.amountInr)
        assertFalse(staticParsed.isAmountLocked)
    }

    @Test
    fun `upi uri parser normalizes Indian mobile numbers`() {
        assertEquals("9876543210", UpiUriParser.normalizeIndianMobile("+91 98765-43210"))
        assertEquals("9876543210", UpiUriParser.normalizeIndianMobile("09876543210"))
        assertNull(UpiUriParser.normalizeIndianMobile("12345"))
    }

    @Test
    fun `bank sms parser detects SBI and HDFC UPI confirmations and ignores OTP`() {
        val sbiSms = "Dear UPI user A/C X1234 debited by 450.00 on date 10Dec26 trf to SHARMA STORES Refno 634512987654. If not u? call 1800111109 -SBI"
        val parsedSbi = BankSmsParser.parse("AD-SBIINB", sbiSms)
        assertEquals(SmsPaymentOutcome.CONFIRMED_DEBIT, parsedSbi.outcome)
        assertEquals("634512987654", parsedSbi.utrNumber)

        val hdfcSms = "Amt Sent Rs.250.00 From HDFC Bank A/C *4321 To RAMESH KUMAR On 10-12-26 Ref 412345678901"
        val parsedHdfc = BankSmsParser.parse("VM-HDFCBK", hdfcSms)
        assertEquals(SmsPaymentOutcome.CONFIRMED_DEBIT, parsedHdfc.outcome)
        assertEquals(250.0, parsedHdfc.amount!!, 0.01)
        assertEquals("412345678901", parsedHdfc.utrNumber)

        val failedSms = "Your UPI txn of INR 500.00 via *99# has failed due to invalid PIN. Ref 998877665544 -ICICI Bank"
        val parsedFailed = BankSmsParser.parse("JD-ICICIB", failedSms)
        assertEquals(SmsPaymentOutcome.FAILED, parsedFailed.outcome)

        val otpSms = "123456 is your OTP for HDFC Bank UPI PIN reset. Do not share with anyone."
        val parsedOtp = BankSmsParser.parse("VM-HDFCBK", otpSms)
        assertEquals(SmsPaymentOutcome.IRRELEVANT, parsedOtp.outcome)
    }

    @Test
    fun `repository reconciles pending payment when confirmation sms arrives`() = runTest {
        val txId = repository.createTransaction(
            payeeName = "Ramesh",
            payeeAddress = "9876543210@upi",
            payeePhone = "9876543210",
            amountInr = "250",
            note = "Lunch",
            method = PaymentMethod.IVR_123PAY,
            bankName = "HDFC Bank",
            simLabel = "SIM 1",
            ivrOrUssdTarget = "08045163666",
            initialStatus = PaymentStatus.PENDING_SMS
        )

        val parsed = BankSmsParser.parse(
            sender = "VM-HDFCBK",
            body = "Rs.250.00 debited from A/C **4321 via UPI to Ramesh. UPI Ref No 512345678912"
        )
        val updated = repository.reconcileSms(parsed)
        assertNotNull(updated)
        assertEquals(txId, updated!!.id)
        assertEquals(PaymentStatus.CONFIRMED.name, updated.status)
        assertEquals("512345678912", updated.utrNumber)

        val stored = repository.allTransactions.first()
        assertEquals(1, stored.size)
        assertEquals(PaymentStatus.CONFIRMED.name, stored.first().status)
    }
}
