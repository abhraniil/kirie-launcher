package dev.kirie.launcher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchMathTest {
    private fun calc(s: String) = Calculator.evaluate(s)

    @Test
    fun `thousands separators are not decimal points`() {
        val dot = java.util.Locale.US
        val india = java.util.Locale("en", "IN")
        val comma = java.util.Locale.GERMANY
        assertEquals(1001.0, Calculator.evaluate("1,000+1", dot)!!, 1e-9)
        assertEquals(1001.5, Calculator.evaluate("1,000.5+1", dot)!!, 1e-9)
        assertEquals(200000.0, Calculator.evaluate("1,00,000*2", india)!!, 1e-9)
        assertEquals(500000.0, Calculator.evaluate("1,000,000/2", dot)!!, 1e-9)
        assertEquals(2.5, Calculator.evaluate("1,5+1", dot)!!, 1e-9)
        assertEquals(1.5, Calculator.evaluate("0,500+1", dot)!!, 1e-9)
        assertEquals(2.5, Calculator.evaluate("1,500+1", comma)!!, 1e-9)
        assertEquals(1001.0, Calculator.evaluate("1.000+1", comma)!!, 1e-9)
        assertEquals(2.5, Calculator.evaluate("1.5+1", comma)!!, 1e-9)
        assertEquals(1000.0, UnitConverter.convert("1,000 km to mi", dot)!!.input, 1e-9)
        assertEquals(1000.0, UnitConverter.convert("1.000 km to mi", comma)!!.input, 1e-9)
        assertEquals(1.5, UnitConverter.convert("1,5 km to mi", comma)!!.input, 1e-9)
    }

    @Test
    fun arithmetic() {
        assertEquals(7.0, calc("1+2*3")!!, 1e-9)
        assertEquals(9.0, calc("(1+2)*3")!!, 1e-9)
        assertEquals(2.5, calc("5/2")!!, 1e-9)
        assertEquals(1024.0, calc("2^10")!!, 1e-9)
        assertEquals(15.0, calc("50% * 30")!!, 1e-9)
        assertEquals(-4.0, calc("-2*2")!!, 1e-9)
        assertEquals(12.0, calc("3 × 4")!!, 1e-9)
        assertEquals(3.0, calc("9 ÷ 3")!!, 1e-9)
    }

    @Test
    fun phoneCalculatorShortcuts() {
        assertEquals(12.0, calc("15% of 80")!!, 1e-9)
        assertEquals(12.0, calc("15%of80")!!, 1e-9)
        assertEquals(220.0, calc("200 + 10%")!!, 1e-9)
        assertEquals(180.0, calc("200 - 10%")!!, 1e-9)
        assertEquals(20.0, calc("200 * 10%")!!, 1e-9)
        assertEquals(4.0, calc("√16")!!, 1e-9)
        assertEquals(5.0, calc("sqrt 25")!!, 1e-9)
        assertEquals(Math.PI * 2, calc("2π")!!, 1e-9)
        assertEquals(Math.PI, calc("pi")!!, 1e-9)
        assertEquals(14.0, calc("2(3+4)")!!, 1e-9)
        assertEquals(6.0, calc("2√9")!!, 1e-9)
    }

    @Test
    fun notCalculations() {
        assertNull(calc("pizza"))
        assertNull(calc("(555) 123-4567"))
        assertNull(calc("√-4"))
        assertNull(calc("5 of 80"))
        assertNull(calc("42"))
        assertNull(calc("+491701234567"))
        assertNull(calc("maps"))
        assertNull(calc("1/0"))
        assertNull(calc("(1+2"))
        assertNull(calc("2+"))
    }

    @Test
    fun formatting() {
        assertEquals("7", Calculator.format(7.0))
        assertEquals("0.3333333333", Calculator.format(1.0 / 3))
        assertEquals("2.5", Calculator.format(2.5))
    }

    @Test
    fun conversions() {
        assertEquals(6.2137, UnitConverter.convert("10 km to mi")!!.value, 1e-3)
        assertEquals(11.023, UnitConverter.convert("5 kg in lbs")!!.value, 1e-3)
        assertEquals(100.0, UnitConverter.convert("212 f to c")!!.value, 1e-9)
        assertEquals(2048.0, UnitConverter.convert("2 gb = mb")!!.value, 1e-9)
        assertEquals("°C", UnitConverter.convert("212 F to C")!!.to)
        assertEquals(90.0, UnitConverter.convert("1.5 hours in minutes")!!.value, 1e-9)
    }

    @Test
    fun notConversions() {
        assertNull(UnitConverter.convert("5 m"))
        assertNull(UnitConverter.convert("3 g"))
        assertNull(UnitConverter.convert("2 days"))
        assertNull(UnitConverter.convert("10 km to"))
        assertNull(UnitConverter.convert("10 km to kg"))
        assertNull(UnitConverter.convert("km to mi"))
        assertNull(UnitConverter.convert("how to cook rice"))
    }

    @Test
    fun bareAmountsConvertAcrossSystems() {
        val km = UnitConverter.convert("10 km")!!
        assertEquals("mi", km.to)
        assertEquals(6.2137, km.value, 1e-3)
        assertEquals("km", UnitConverter.convert("26.2 miles")!!.to)
        assertEquals(154.32, UnitConverter.convert("70kg")!!.value, 1e-2)
        assertEquals(22.222, UnitConverter.convert("72 °F")!!.value, 1e-3)
        assertEquals("°F", UnitConverter.convert("20 celsius")!!.to)
        assertEquals("ml", UnitConverter.convert("2 cups")!!.to)
        assertEquals("mph", UnitConverter.convert("100 km/h")!!.to)
    }

    @Test
    fun absurdlyLongInputsGiveNoAnswer() {
        val digits = "9".repeat(400)
        assertNull(UnitConverter.convert("$digits km to mi"))
        assertNull(UnitConverter.convert("$digits km"))
        assertNull(calc("(".repeat(20_000) + "1+1"))
    }
}
