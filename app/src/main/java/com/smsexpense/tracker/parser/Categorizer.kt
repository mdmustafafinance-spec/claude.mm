package com.smsexpense.tracker.parser

/**
 * Maps a merchant name / SMS body to a spending category via keyword matching.
 * Categories are intentionally coarse so the dashboard stays readable.
 */
object Categorizer {

    const val UNCATEGORIZED = "Other"

    private val rules: List<Pair<String, List<String>>> = listOf(
        "Food & Dining" to listOf(
            "swiggy", "zomato", "dominos", "mcdonald", "kfc", "restaurant", "cafe",
            "starbucks", "pizza", "biryani", "eatfit", "dunzo", "food"
        ),
        "Groceries" to listOf(
            "bigbasket", "blinkit", "grofers", "zepto", "dmart", "grocery", "supermarket",
            "reliance fresh", "more retail", "instamart"
        ),
        "Shopping" to listOf(
            "amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "tatacliq",
            "lifestyle", "shoppers stop", "mall", "store", "retail"
        ),
        "Transport" to listOf(
            "uber", "ola", "rapido", "irctc", "metro", "petrol", "fuel", "hpcl", "iocl",
            "bpcl", "indian oil", "fastag", "parking", "redbus", "makemytrip", "ixigo"
        ),
        "Bills & Utilities" to listOf(
            "electricity", "water bill", "gas", "broadband", "airtel", "jio", "vodafone",
            "vi ", "recharge", "dth", "tata power", "bescom", "bill payment", "bbps"
        ),
        "Entertainment" to listOf(
            "netflix", "spotify", "hotstar", "prime video", "bookmyshow", "pvr", "inox",
            "youtube", "gaming", "playstation"
        ),
        "Health" to listOf(
            "pharmacy", "apollo", "pharmeasy", "1mg", "netmeds", "hospital", "clinic",
            "diagnostic", "medical", "practo"
        ),
        "Transfers" to listOf(
            "upi", "imps", "neft", "rtgs", "vpa", "@ok", "@ybl", "@paytm", "transfer"
        ),
        "Investments" to listOf(
            "zerodha", "groww", "upstox", "mutual fund", "sip", "kuvera", "coin", "stock"
        ),
        "Income" to listOf(
            "salary", "credited by", "interest", "cashback", "refund"
        )
    )

    fun categorize(merchant: String, body: String): String {
        val haystack = (merchant + " " + body).lowercase()
        for ((category, keywords) in rules) {
            if (keywords.any { haystack.contains(it) }) return category
        }
        return UNCATEGORIZED
    }
}
