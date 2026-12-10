package com.example.domain

data class BankOption(
    val code: String,
    val name: String,
    val shortName: String,
    val ifscPrefix: String,
    val smsSenderTokens: List<String>
)

data class IvrNumberOption(
    val id: String,
    val displayNumber: String,
    val dialNumber: String,
    val label: String,
    val subtitle: String
)

object IndianBanks {
    val allBanks: List<BankOption> = listOf(
        BankOption("SBI", "State Bank of India", "SBI", "SBIN", listOf("SBIINB", "SBIPSG", "SBIUPI", "CBSSBI", "ATMSBI")),
        BankOption("HDFC", "HDFC Bank", "HDFC", "HDFC", listOf("HDFCBK", "HDFCUPI", "HDFCCC")),
        BankOption("ICICI", "ICICI Bank", "ICICI", "ICIC", listOf("ICICIB", "ICICI", "ICICIH")),
        BankOption("AXIS", "Axis Bank", "Axis", "UTIB", listOf("AXISBK", "AXIS", "AXSUPI")),
        BankOption("KOTAK", "Kotak Mahindra Bank", "Kotak", "KKBK", listOf("KOTAKB", "KOTAK")),
        BankOption("PNB", "Punjab National Bank", "PNB", "PUNB", listOf("PNBSMS", "PNB", "PNBMOB")),
        BankOption("BOB", "Bank of Baroda", "BOB", "BARB", listOf("BOBTXN", "BOBSMS", "BARODA")),
        BankOption("CANARA", "Canara Bank", "Canara", "CNRB", listOf("CANBNK", "CANARA")),
        BankOption("UNION", "Union Bank of India", "Union Bank", "UBIN", listOf("UNIONB", "UBISMS")),
        BankOption("INDUSIND", "IndusInd Bank", "IndusInd", "INDB", listOf("INDUSB", "INDUS")),
        BankOption("YES", "Yes Bank", "Yes Bank", "YESB", listOf("YESBNK", "YESBK")),
        BankOption("IDFC", "IDFC FIRST Bank", "IDFC First", "IDFB", listOf("IDFCFB", "IDFCBK")),
        BankOption("FEDERAL", "Federal Bank", "Federal", "FDRL", listOf("FEDBNK", "FEDERL")),
        BankOption("INDIAN", "Indian Bank", "Indian Bank", "IDIB", listOf("INDBNK", "INDNBK")),
        BankOption("BOI", "Bank of India", "BOI", "BKID", listOf("BOIIND", "BOISMS")),
        BankOption("CENTRAL", "Central Bank of India", "Central Bank", "CBIN", listOf("CENTBK", "CBOI")),
        BankOption("AIRTEL", "Airtel Payments Bank", "Airtel Bank", "AIRP", listOf("AIRBNK", "AIRTEL")),
        BankOption("PAYTM", "Paytm Payments Bank", "Paytm Bank", "PYTM", listOf("PYTM", "PAYTMB"))
    )

    val ivrNumbers: List<IvrNumberOption> = listOf(
        IvrNumberOption(
            id = "npci_primary",
            displayNumber = "080 4516 3666",
            dialNumber = "08045163666",
            label = "NPCI 123Pay Primary",
            subtitle = "Official pan-India UPI voice payment line"
        ),
        IvrNumberOption(
            id = "npci_tollfree_alt",
            displayNumber = "6366 200 200",
            dialNumber = "6366200200",
            label = "NPCI 123Pay Express",
            subtitle = "Alternate official NPCI voice banking number"
        ),
        IvrNumberOption(
            id = "npci_secondary",
            displayNumber = "080 4516 3581",
            dialNumber = "08045163581",
            label = "NPCI 123Pay Backup",
            subtitle = "Secondary regional IVR gateway"
        )
    )

    val ussdLanguages: List<String> = listOf(
        "English",
        "Hindi",
        "Tamil",
        "Telugu",
        "Kannada",
        "Malayalam",
        "Bengali",
        "Marathi",
        "Gujarati",
        "Punjabi"
    )

    fun findByCode(code: String): BankOption? = allBanks.firstOrNull { it.code == code }
}
