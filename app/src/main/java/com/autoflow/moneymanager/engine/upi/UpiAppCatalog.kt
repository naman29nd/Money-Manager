package com.autoflow.moneymanager.engine.upi

data class UpiAppEntry(
    val packageName: String,
    val displayName: String
)

object UpiAppCatalog {

    val DEFAULT_APPS: List<UpiAppEntry> = listOf(
        UpiAppEntry("com.dreamplug.androidapp", "CRED"),
        UpiAppEntry("com.jupiter.money", "Jupiter"),
        UpiAppEntry("money.jupiter.app", "Jupiter"),
        UpiAppEntry("com.phonepe.app", "PhonePe"),
        UpiAppEntry("net.one97.paytm", "Paytm"),
        UpiAppEntry("in.gokiwi.kiwitpap", "Kiwi"),
        UpiAppEntry("in.org.npci.upiapp", "BHIM"),
        UpiAppEntry("co.popclub.app", "POP UPI"),
        UpiAppEntry("com.google.android.apps.nbu.paisa.user", "Google Pay"),
        UpiAppEntry("com.csam.icici.bank.imobile", "ICICI iMobile"),
        UpiAppEntry("com.snapwork.hdfc", "HDFC Bank"),
        UpiAppEntry("com.hdfcbank.payzapp", "PayZapp"),
        UpiAppEntry("com.indusind.indie", "INDIE / IndusInd"),
        UpiAppEntry("com.fss.indus", "IndusMobile"),
        UpiAppEntry("com.idfcfirstbank.optimus", "IDFC FIRST Bank"),
        UpiAppEntry("in.amazon.mShop.android.shopping", "Amazon Pay")
    )

    val DEFAULT_PACKAGE_SET: Set<String> = DEFAULT_APPS.map { it.packageName }.toSet()

    fun isPackageAllowed(packageName: String, customPackages: Set<String>): Boolean {
        if (packageName.isBlank()) return false
        return packageName in DEFAULT_PACKAGE_SET || packageName in customPackages
    }
}
