package com.privacyguard.app.domain

import com.privacyguard.app.export.ReportExporter
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvEscapeTest {
    @Test
    fun quotesAndNeutralisesFormulas() {
        assertEquals("plain", ReportExporter.csvEscape("plain"))
        assertEquals("\"a,b\"", ReportExporter.csvEscape("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", ReportExporter.csvEscape("say \"hi\""))
        assertEquals("'=HYPERLINK(1)", ReportExporter.csvEscape("=HYPERLINK(1)"))
    }
}
