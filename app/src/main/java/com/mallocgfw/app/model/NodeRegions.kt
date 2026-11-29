package com.mallocgfw.app.model

import java.util.Locale

/**
 * Which country or region a node exits in, read from its name: a flag emoji
 * first, then place names (Chinese, English, cities), then ISO codes written
 * as their own token ("HK 01", "jp-2"). Used to keep automatic selection
 * inside one country.
 *
 * Relay nodes often name the entry city too ("上海 → 香港 IPLC", "深港专线"):
 * mainland China counts only when nothing else matched.
 */
object NodeRegions {
    data class Region(val code: String, val zh: String, val en: String, val ru: String) {
        val flag: String get() = flagOf(code)
        fun displayName(): String = tr(zh, en, ru)
    }

    private val table: List<Pair<Region, List<String>>> = listOf(
        Region("HK", "香港", "Hong Kong", "Гонконг") to listOf("香港", "hong kong", "hongkong", "hkg"),
        Region("TW", "台湾", "Taiwan", "Тайвань") to listOf("台湾", "臺灣", "台北", "新北", "彰化", "高雄", "taiwan", "taipei"),
        Region("MO", "澳门", "Macau", "Макао") to listOf("澳门", "澳門", "macau", "macao"),
        Region("JP", "日本", "Japan", "Япония") to listOf("日本", "东京", "東京", "大阪", "埼玉", "名古屋", "japan", "tokyo", "osaka"),
        Region("KR", "韩国", "South Korea", "Южная Корея") to listOf("韩国", "韓國", "首尔", "首爾", "春川", "korea", "seoul"),
        Region("SG", "新加坡", "Singapore", "Сингапур") to listOf("新加坡", "狮城", "singapore"),
        Region("US", "美国", "United States", "США") to listOf(
            "美国", "美國", "洛杉矶", "圣何塞", "硅谷", "纽约", "西雅图", "芝加哥", "达拉斯", "凤凰城", "波特兰", "弗里蒙特", "阿什本", "迈阿密", "亚特兰大", "拉斯维加斯",
            "united states", "america", "los angeles", "san jose", "silicon valley", "new york", "seattle", "chicago", "dallas", "phoenix", "portland", "fremont", "ashburn", "miami", "atlanta", "las vegas", "usa",
        ),
        Region("CA", "加拿大", "Canada", "Канада") to listOf("加拿大", "多伦多", "温哥华", "蒙特利尔", "canada", "toronto", "vancouver", "montreal"),
        Region("GB", "英国", "United Kingdom", "Великобритания") to listOf("英国", "英國", "伦敦", "united kingdom", "britain", "london", "manchester"),
        Region("DE", "德国", "Germany", "Германия") to listOf("德国", "德國", "法兰克福", "germany", "frankfurt", "berlin", "nuremberg"),
        Region("FR", "法国", "France", "Франция") to listOf("法国", "法國", "巴黎", "france", "paris", "marseille"),
        Region("NL", "荷兰", "Netherlands", "Нидерланды") to listOf("荷兰", "荷蘭", "阿姆斯特丹", "netherlands", "amsterdam"),
        Region("RU", "俄罗斯", "Russia", "Россия") to listOf("俄罗斯", "俄羅斯", "莫斯科", "圣彼得堡", "伯力", "russia", "moscow", "россия", "москва"),
        Region("IN", "印度", "India", "Индия") to listOf("印度", "孟买", "india", "mumbai"),
        Region("AU", "澳大利亚", "Australia", "Австралия") to listOf("澳大利亚", "澳洲", "悉尼", "墨尔本", "australia", "sydney", "melbourne"),
        Region("TR", "土耳其", "Türkiye", "Турция") to listOf("土耳其", "伊斯坦布尔", "turkey", "türkiye", "turkiye", "istanbul"),
        Region("AR", "阿根廷", "Argentina", "Аргентина") to listOf("阿根廷", "argentina", "buenos aires"),
        Region("BR", "巴西", "Brazil", "Бразилия") to listOf("巴西", "brazil", "são paulo", "sao paulo"),
        Region("MY", "马来西亚", "Malaysia", "Малайзия") to listOf("马来西亚", "吉隆坡", "malaysia", "kuala lumpur"),
        Region("TH", "泰国", "Thailand", "Таиланд") to listOf("泰国", "曼谷", "thailand", "bangkok"),
        Region("VN", "越南", "Vietnam", "Вьетнам") to listOf("越南", "vietnam", "viet nam", "hanoi", "ho chi minh"),
        Region("PH", "菲律宾", "Philippines", "Филиппины") to listOf("菲律宾", "马尼拉", "philippines", "manila"),
        Region("ID", "印度尼西亚", "Indonesia", "Индонезия") to listOf("印尼", "印度尼西亚", "雅加达", "indonesia", "jakarta"),
        Region("IT", "意大利", "Italy", "Италия") to listOf("意大利", "米兰", "italy", "milan"),
        Region("ES", "西班牙", "Spain", "Испания") to listOf("西班牙", "马德里", "spain", "madrid"),
        Region("CH", "瑞士", "Switzerland", "Швейцария") to listOf("瑞士", "苏黎世", "switzerland", "zurich"),
        Region("SE", "瑞典", "Sweden", "Швеция") to listOf("瑞典", "斯德哥尔摩", "sweden", "stockholm"),
        Region("FI", "芬兰", "Finland", "Финляндия") to listOf("芬兰", "赫尔辛基", "finland", "helsinki"),
        Region("NO", "挪威", "Norway", "Норвегия") to listOf("挪威", "norway", "oslo"),
        Region("IE", "爱尔兰", "Ireland", "Ирландия") to listOf("爱尔兰", "ireland", "dublin"),
        Region("AT", "奥地利", "Austria", "Австрия") to listOf("奥地利", "austria", "vienna"),
        Region("PL", "波兰", "Poland", "Польша") to listOf("波兰", "华沙", "poland", "warsaw"),
        Region("UA", "乌克兰", "Ukraine", "Украина") to listOf("乌克兰", "ukraine", "kyiv", "kiev"),
        Region("KZ", "哈萨克斯坦", "Kazakhstan", "Казахстан") to listOf("哈萨克", "kazakhstan", "almaty", "казахстан"),
        Region("AE", "阿联酋", "UAE", "ОАЭ") to listOf("阿联酋", "迪拜", "united arab emirates", "dubai", "emirates"),
        Region("IL", "以色列", "Israel", "Израиль") to listOf("以色列", "israel"),
        Region("ZA", "南非", "South Africa", "ЮАР") to listOf("南非", "south africa", "johannesburg"),
        Region("MX", "墨西哥", "Mexico", "Мексика") to listOf("墨西哥", "mexico"),
        Region("CN", "中国大陆", "Mainland China", "Китай") to listOf("中国", "上海", "北京", "广州", "深圳", "杭州", "成都", "china"),
    )

    private val byCode: Map<String, Region> = table.associate { it.first.code to it.first }

    /** Every country and region known by name. */
    val all: List<Region> get() = table.map { it.first }

    /** Codes written as a token of their own; the first group also lower case ("hk01", "jp-2"). */
    private val looseCodes = setOf("HK", "TW", "JP", "KR", "SG", "US", "UK", "DE", "RU")
    /** Upper case only. Not codes that are also common words or labels: NO, IT, ID, IN, MY, AT… */
    private val strictCodes = setOf("HK", "TW", "MO", "JP", "KR", "SG", "US", "UK", "GB", "DE", "FR", "NL", "RU", "CA", "AU", "TR", "BR", "TH", "VN", "PH", "AE", "KZ", "UA")
    private val codeToken = Regex("(?<![A-Za-z])([A-Za-z]{2})(?![A-Za-z])")

    fun region(code: String): Region? = byCode[code.uppercase(Locale.ROOT)] ?: unknown(code)

    /** A flag-only code we have no names for (e.g. 🇪🇪): named by its code. */
    private fun unknown(code: String): Region? {
        val upper = code.uppercase(Locale.ROOT)
        if (upper.length != 2 || !upper.all { it in 'A'..'Z' }) return null
        return Region(upper, upper, upper, upper)
    }

    fun detect(node: ServerNode): Region? = detect(node.name)

    fun detect(name: String): Region? {
        val found = mutableListOf<Pair<Int, String>>()
        // Flags: two regional indicator symbols.
        val codePoints = name.codePoints().toArray()
        var charIndex = 0
        for (i in codePoints.indices) {
            val a = codePoints[i]
            if (a in REGIONAL_A..REGIONAL_Z && i + 1 < codePoints.size && codePoints[i + 1] in REGIONAL_A..REGIONAL_Z) {
                val code = "${'A' + (a - REGIONAL_A)}${'A' + (codePoints[i + 1] - REGIONAL_A)}"
                val mapped = if (code == "UK") "GB" else code
                // Flags beat every name: they are placed for the exit.
                found += (charIndex - 1_000_000) to mapped
            }
            charIndex += Character.charCount(a)
        }
        val lower = name.lowercase(Locale.ROOT)
        for ((region, words) in table) {
            for (word in words) {
                val at = lower.indexOf(word)
                if (at >= 0) found += at to region.code
            }
        }
        codeToken.findAll(name).forEach { match ->
            val token = match.value
            val upper = token.uppercase(Locale.ROOT)
            val accepted = (token == upper && upper in strictCodes) || upper in looseCodes
            if (accepted) found += match.range.first to (if (upper == "UK") "GB" else upper)
        }
        if (found.isEmpty()) return null
        val ordered = found.sortedBy { it.first }
        val code = ordered.firstOrNull { it.second != "CN" }?.second ?: "CN"
        return region(code)
    }

    fun flagOf(code: String): String {
        val upper = code.uppercase(Locale.ROOT)
        if (upper.length != 2 || !upper.all { it in 'A'..'Z' }) return ""
        return String(Character.toChars(REGIONAL_A + (upper[0] - 'A'))) + String(Character.toChars(REGIONAL_A + (upper[1] - 'A')))
    }

    private const val REGIONAL_A = 0x1F1E6
    private const val REGIONAL_Z = 0x1F1FF
}
