package com.sanya.pixelcalc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Units are stored as decimal factors relative to one reference unit per category. */
object Conversions {
    data class Category(val name: String, val units: List<Pair<String, BigDecimal>>)
    private fun group(name: String, vararg definitions: String) = Category(name, definitions.map {
        it.substringBefore('=') to it.substringAfter('=').toBigDecimal()
    })
    val categories = listOf(
        group("Длина","Метр (м)=1","Сантиметр (см)=0.01","Километр (км)=1000","Миллиметр (мм)=0.001",
            "Дюйм (in)=0.0254","Фут (ft)=0.3048","Ярд (yd)=0.9144","Миля (mi)=1609.344","Морская миля=1852"),
        group("Масса","Килограмм (кг)=1","Грамм (г)=0.001","Миллиграмм (мг)=0.000001","Тонна (т)=1000",
            "Фунт (lb)=0.45359237","Унция (oz)=0.028349523125"),
        group("Температура","Цельсий (°C)=1","Фаренгейт (°F)=1","Кельвин (K)=1"),
        group("Площадь","Квадратный метр (м²)=1","Сотка=100","Гектар (га)=10000",
            "Квадратный километр (км²)=1000000","Квадратный сантиметр (см²)=0.0001","Акр=4046.8564224","Квадратный фут=0.09290304"),
        group("Объём","Литр (л)=1","Миллилитр (мл)=0.001","Кубометр (м³)=1000","Галлон США=3.785411784",
            "Кубический сантиметр (см³)=0.001","Жидкая унция США=0.0295735295625"),
        group("Скорость","км/ч=1","м/с=3.6","Мили в час=1.609344","Узлы=1.852"),
        group("Время","Час=3600","Минута=60","Секунда=1","Миллисекунда=0.001","Сутки=86400","Неделя=604800"),
        group("Данные","Мегабайт (MB)=1000000","Мебибайт (MiB)=1048576","Бит=0.125","Байт=1",
            "Килобайт (kB)=1000","Кибибайт (KiB)=1024","Гигабайт (GB)=1000000000",
            "Гибибайт (GiB)=1073741824","Терабайт (TB)=1000000000000","Тебибайт (TiB)=1099511627776"),
        group("Давление","Бар=100000","Атмосфера=101325","Паскаль (Па)=1","Килопаскаль (кПа)=1000",
            "мм рт. ст.=133.322387415","psi=6894.757293168"),
        group("Энергия","Джоуль (Дж)=1","Килокалория (ккал)=4184","Килоджоуль (кДж)=1000","Вт·ч=3600","кВт·ч=3600000"),
        group("Угол","Градус=1","Радиан=57.29577951308232","Оборот=360","Град=0.9")
    )
    private val mc = MathContext.DECIMAL128
    fun convert(x: BigDecimal, category: Int, from: Int, to: Int): BigDecimal? {
        val c = categories[category]
        val output = if (c.name == "Температура") {
            val freezing = BigDecimal("273.15")
            val slope = BigDecimal("1.8")
            val thirtyTwo = BigDecimal("32")
            val centigrade = when (from) {
                1 -> (x - thirtyTwo).divide(slope,mc)
                2 -> x - freezing
                else -> x
            }
            if (centigrade < -freezing) return null
            when (to) {
                1 -> centigrade * slope + thirtyTwo
                2 -> centigrade + freezing
                else -> centigrade
            }
        } else (x * c.units[from].second).divide(c.units[to].second,mc)
        return output.round(MathContext(16,RoundingMode.HALF_UP)).stripTrailingZeros()
    }

    data class Bill(val total: BigDecimal, val delta: BigDecimal, val share: BigDecimal)
    fun bill(amount: BigDecimal, percent: BigDecimal, people: Int, discount: Boolean): Bill? {
        if (amount.signum() < 0 || percent.signum() < 0 || people !in 1..100000 ||
            (discount && percent > BigDecimal(100))) return null
        val delta = (amount * percent).movePointLeft(2).setScale(2,RoundingMode.HALF_UP)
        val total = (if (discount) amount - delta else amount + delta).setScale(2,RoundingMode.HALF_UP)
        return Bill(total,delta,total.divide(people.toBigDecimal(),2,RoundingMode.HALF_UP))
    }
}
