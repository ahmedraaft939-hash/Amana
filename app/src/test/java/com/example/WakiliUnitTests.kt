package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.auth.isFirebaseInitialized
import com.example.auth.resolveDefaultWebClientId
import com.example.data.CurrencyOption
import com.example.data.ExcelExporter
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.ExpenseFilter
import com.example.data.OperationType
import com.example.data.PaymentMethod
import com.example.data.UserRole
import com.example.data.handleFirestoreError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WakiliUnitTests {

    @Test
    fun `firebase helpers work with or without google-services json`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        val clientId = resolveDefaultWebClientId(context)
        if (resId == 0) {
            assertFalse("Firebase should not be initialized without google-services.json", isFirebaseInitialized(context))
            assertNull("default_web_client_id should resolve safely to null", clientId)
        } else {
            assertTrue("Expected valid OAuth web client ID", !clientId.isNullOrBlank() && clientId.endsWith(".apps.googleusercontent.com"))
        }
    }

    @Test
    fun `firestore error handler does not crash when firebase is uninitialized`() {
        val json = handleFirestoreError(
            exception = IllegalStateException("test error"),
            operationType = OperationType.GET,
            path = "users/test"
        )
        val obj = org.json.JSONObject(json)
        assertEquals("test error", obj.getString("error"))
        assertEquals("users/test", obj.getString("path"))
        assertEquals("get", obj.getString("operationType"))
    }

    @Test
    fun `model enum parsers fallback safely on unknown values`() {
        assertEquals(UserRole.AGENT, UserRole.fromRaw("UNKNOWN"))
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromRaw("UNKNOWN"))
        assertEquals(PaymentMethod.CASH, PaymentMethod.fromRaw("UNKNOWN"))
        assertEquals(CurrencyOption.EGP, CurrencyOption.fromCode("UNKNOWN"))
        assertEquals(CurrencyOption.SAR, CurrencyOption.fromCode("SAR"))
    }

    @Test
    fun `expense filter tracks active state and count accurately`() {
        val empty = ExpenseFilter()
        assertFalse(empty.isActive)
        assertEquals(0, empty.activeFilterCount)

        val searchOnly = ExpenseFilter(searchQuery = "أسمنت")
        assertTrue(searchOnly.isActive)
        assertEquals(0, searchOnly.activeFilterCount)

        val multi = ExpenseFilter(
            startDateMillis = 1_700_000_000_000L,
            categories = setOf(ExpenseCategory.CONSTRUCTION),
            paymentMethods = setOf(PaymentMethod.CASH),
            projectName = "فيلا",
            currency = CurrencyOption.EGP
        )
        assertTrue(multi.isActive)
        assertEquals(5, multi.activeFilterCount)
    }

    @Test
    fun `excel exporter produces valid xlsx zip with valid xml and fallback date`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expenses = listOf(
            Expense(
                id = "1",
                title = "أسمنت & حديد <تشطيب>",
                amount = 1500.5,
                currency = CurrencyOption.EGP.code,
                category = ExpenseCategory.CONSTRUCTION.name,
                projectName = "عمارة \"التجمع\"",
                beneficiary = "المقاول",
                notes = "دفعة أولى",
                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                authorName = "أحمد",
                executionDateMillis = 1_700_000_000_000L,
                executionDateKey = ""
            )
        )

        val result = ExcelExporter.exportExpensesToXlsx(
            context = context,
            workspaceName = "سجل <اختبار>",
            exportedBy = "أحمد",
            expenses = expenses,
            filterSummary = "جميع المصاريف"
        )
        assertTrue("Expected export success", result.isSuccess)
        val file = result.getOrThrow()
        assertTrue(file.exists() && file.length() > 0L)

        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val expectedEntries = setOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels",
            "xl/styles.xml",
            "xl/worksheets/sheet1.xml",
            "xl/worksheets/sheet2.xml"
        )

        ZipFile(file).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            assertEquals(expectedEntries, names)
            expectedEntries.forEach { entryName ->
                val bytes = zip.getInputStream(zip.getEntry(entryName)).readBytes()
                val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
                assertTrue(doc.documentElement.nodeName.isNotBlank())
            }
            val sheet1 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).bufferedReader().readText()
            assertTrue("Expected RTL view", sheet1.contains("rightToLeft=\"1\""))
            assertTrue("Expected SUM formula", sheet1.contains("SUM(D2:D2)"))
            assertTrue("Expected XML escaped title", sheet1.contains("أسمنت &amp; حديد &lt;تشطيب&gt;"))
            assertTrue("Expected fallback formatted date", sheet1.contains("2023-11-"))
        }
    }

    @Test
    fun `excel exporter handles empty expense list cleanly`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val result = ExcelExporter.exportExpensesToXlsx(
            context = context,
            workspaceName = "فارغ",
            exportedBy = "أحمد",
            expenses = emptyList(),
            filterSummary = "الكل"
        )
        assertTrue(result.isSuccess)
        val file = result.getOrThrow()
        ZipFile(file).use { zip ->
            val sheet2 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet2.xml")).bufferedReader().readText()
            assertTrue(sheet2.contains("لا توجد مصاريف"))
        }
    }
}
