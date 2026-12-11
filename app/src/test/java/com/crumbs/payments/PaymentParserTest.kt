package com.crumbs.payments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentParserTest {
    private fun notice(title: String, text: String) = Notice(title, text, "test")

    private fun crumb(title: String, text: String): String? {
        val parsed = PaymentParser.parse(notice(title, text)) ?: return null
        return "${Money.crumb(Money.roundUpCents(parsed.payment.amountCents))} for ${parsed.destination.label}"
    }

    @Test
    fun googlePlayChargeBecomes51CentsForAlphabet() {
        assertEquals("51¢ for Alphabet", crumb("Google Play", "$7.49 with Visa ••4242"))
    }

    @Test
    fun bankStyleSentenceNamesTheSameCompany() {
        assertEquals("51¢ for Alphabet", crumb("Card payment", "You paid $7.49 to Google Play with card ending 4242"))
    }

    @Test
    fun mcdonaldsLunchBecomes70Cents() {
        assertEquals("70¢ for McDonald's", crumb("McDonald’s", "$9.30 with Visa ••4242"))
    }

    @Test
    fun unlistedShopGoesToTheDefaultJar() {
        val parsed = PaymentParser.parse(notice("Card payment", "You paid $4.25 at Sunrise Corner Shop"))!!
        assertEquals(Destination.DefaultJar, parsed.destination)
        assertEquals("Sunrise Corner Shop", parsed.payment.merchant)
        assertEquals(75, Money.roundUpCents(parsed.payment.amountCents))
    }

    @Test
    fun thousandsSeparatorIsRead() {
        val parsed = PaymentParser.parse(notice("Amazon", "Payment of $1,249.10 charged to your card"))!!
        assertEquals(124_910, parsed.payment.amountCents)
        assertEquals("Amazon", parsed.destination.label)
    }

    @Test
    fun advertWithAPriceIsNotAPayment() {
        assertNull(PaymentParser.parse(notice("YouTube", "Premium is now $13.99 a month. Try it free.")))
    }

    @Test
    fun messageWithoutAnAmountIsNotAPayment() {
        assertNull(PaymentParser.parse(notice("Bank", "Your payment is due tomorrow")))
    }

    @Test
    fun brandInsideAnotherWordDoesNotMatch() {
        val parsed = PaymentParser.parse(notice("Card payment", "You paid $3.10 at Googleplex Cafe"))!!
        assertEquals(Destination.DefaultJar, parsed.destination)
    }

    @Test
    fun wholeDollarPaymentLeavesNoCrumb() {
        assertEquals(0, Money.roundUpCents(800))
        assertEquals("$1.20", Money.crumb(120))
    }

    @Test
    fun aPaymentMadeWithGooglePayGoesToTheShopNotToAlphabet() {
        val parsed = PaymentParser.parse(notice("Google Pay", "You paid $4.25 at Sunrise Corner Shop"))!!
        assertEquals(Destination.DefaultJar, parsed.destination)
        assertEquals("60¢ for Starbucks", crumb("Google Wallet", "You paid $5.40 at Starbucks with Visa ••4242"))
    }
}
