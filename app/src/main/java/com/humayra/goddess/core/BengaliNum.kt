package com.humayra.goddess.core

/** বাংলা ও ইংরেজি সংখ্যা-শব্দ থেকে সংখ্যা। ০–৯৯ বদ্ধ সেট, তাই তালিকা সম্পূর্ণ। */
object BengaliNum {

    private val words: List<Pair<String, Int>> = listOf(
        "শূন্য" to 0, "zero" to 0, "এক" to 1, "one" to 1, "দুই" to 2, "দু" to 2, "two" to 2,
        "তিন" to 3, "three" to 3, "চার" to 4, "four" to 4, "পাঁচ" to 5, "five" to 5,
        "ছয়" to 6, "six" to 6, "সাত" to 7, "seven" to 7, "আট" to 8, "eight" to 8,
        "নয়" to 9, "nine" to 9,
        "দশ" to 10, "ten" to 10, "এগারো" to 11, "eleven" to 11, "বারো" to 12, "twelve" to 12,
        "তেরো" to 13, "thirteen" to 13, "চৌদ্দ" to 14, "fourteen" to 14,
        "পনেরো" to 15, "fifteen" to 15, "ষোল" to 16, "sixteen" to 16,
        "সতেরো" to 17, "seventeen" to 17, "আঠারো" to 18, "eighteen" to 18,
        "উনিশ" to 19, "nineteen" to 19,
        "বিশ" to 20, "twenty" to 20, "একুশ" to 21, "বাইশ" to 22, "তেইশ" to 23, "চব্বিশ" to 24,
        "পঁচিশ" to 25, "ছাব্বিশ" to 26, "সাতাশ" to 27, "আঠাশ" to 28, "ঊনত্রিশ" to 29,
        "ত্রিশ" to 30, "thirty" to 30, "একত্রিশ" to 31, "বত্রিশ" to 32, "তেত্রিশ" to 33,
        "চৌত্রিশ" to 34, "পঁয়ত্রিশ" to 35, "ছত্রিশ" to 36, "সাঁইত্রিশ" to 37,
        "আটত্রিশ" to 38, "ঊনচল্লিশ" to 39,
        "চল্লিশ" to 40, "forty" to 40, "একচল্লিশ" to 41, "বিয়াল্লিশ" to 42,
        "তেতাল্লিশ" to 43, "চুয়াল্লিশ" to 44, "পঁয়তাল্লিশ" to 45, "ছেচল্লিশ" to 46,
        "সাতচল্লিশ" to 47, "আটচল্লিশ" to 48, "ঊনপঞ্চাশ" to 49
    )

        "পঞ্চাশ" to 50, "fifty" to 50, "একান্ন" to 51, "বায়ান্ন" to 52,
        "তিপ্পান্ন" to 53, "চুয়ান্ন" to 54, "পঞ্চান্ন" to 55, "ছাপ্পান্ন" to 56,
        "সাতান্ন" to 57, "আটান্ন" to 58, "ঊনষাট" to 59,
        "ষাট" to 60, "sixty" to 60, "একষট্টি" to 61, "বাষট্টি" to 62, "তেষট্টি" to 63,
        "চৌষট্টি" to 64, "পঁয়ষট্টি" to 65, "ছেষট্টি" to 66, "সাতষট্টি" to 67,
        "আটষট্টি" to 68, "ঊনসত্তর" to 69,
        "সত্তর" to 70, "seventy" to 70, "একাত্তর" to 71, "বাহাত্তর" to 72,
        "তিয়াত্তর" to 73, "চুয়াত্তর" to 74, "পঁচাত্তর" to 75, "ছিয়াত্তর" to 76,
        "সাতাত্তর" to 77, "আটাত্তর" to 78, "ঊনআশি" to 79,
        "আশি" to 80, "eighty" to 80, "একাশি" to 81, "বিরাশি" to 82, "তিরাশি" to 83,
        "চুরাশি" to 84, "পঁচাশি" to 85, "ছিয়াশি" to 86, "সাতাশি" to 87,
        "আটাশি" to 88, "ঊননব্বই" to 89,
        "নব্বই" to 90, "ninety" to 90, "একানব্বই" to 91, "বিরানব্বই" to 92,
        "তিরানব্বই" to 93, "চুরানব্বই" to 94, "পঁচানব্বই" to 95, "ছিয়ানব্বই" to 96,
        "সাতানব্বই" to 97, "আটানব্বই" to 98, "নিরানব্বই" to 99,
        "একশ" to 100, "hundred" to 100, "দুইশ" to 200, "তিনশ" to 300,
        "চারশ" to 400, "পাঁচশ" to 500, "ছয়শ" to 600, "সাতশ" to 700,
        "আটশ" to 800, "নয়শ" to 900, "হাজার" to 1000, "thousand" to 1000
    )

    private val table: List<Pair<String, Int>> = words
        .map { BengaliRomanizer.fold(it.first) to it.second }
        .filter { it.first.isNotEmpty() }
        .sortedByDescending { it.first.length }

    fun parse(raw: String): Int? {
        val f = BengaliRomanizer.fold(raw)
        if (f.isEmpty()) return null
        var cur = 0
        var found = false
        var i = 0
        while (i < f.length) {
            val hit = table.firstOrNull { f.startsWith(it.first, i) }
            if (hit == null) { i += 1; continue }
            val v = hit.second
            if (v >= 1000) {
                cur = if (cur == 0) v else cur * v
            } else {
                cur += v
            }
            found = true
            i += hit.first.length
        }
        if (!found) return null
        return cur
    }
}
