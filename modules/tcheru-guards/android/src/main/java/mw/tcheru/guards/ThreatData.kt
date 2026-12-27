package mw.tcheru.guards

/**
 * What the phone knows without asking a server.
 *
 * Scam websites come from [SiteList]. Scam numbers are only the ones this person reported:
 * sharing reports between people waits for a server and for advice from MACRA.
 * The money app ids were read from their Google Play pages in December 2026.
 */
object ThreatData {
  val brands = listOf(
    Brand("Airtel", listOf("airtel", "airtelmoney"), listOf("airtel.mw", "airtel.africa", "airtel.com", "airtel.in")),
    Brand("TNM Mpamba", listOf("tnm", "mpamba", "tnmmpamba"), listOf("tnm.co.mw")),
    Brand("National Bank of Malawi", listOf("natbank", "mo626"), listOf("natbank.co.mw")),
    Brand("FDH Bank", listOf("fdh", "fdhbank"), listOf("fdh.co.mw")),
    Brand("NBS Bank", listOf("nbsbank", "nbsmw"), listOf("nbs.mw")),
    Brand("Standard Bank", listOf("standardbank", "stanbic", "stanbicbank"),
      listOf("standardbank.co.mw", "standardbank.com", "standardbank.co.za", "stanbicbank.com")),
    Brand("First Capital Bank", listOf("firstcapitalbank"), listOf("firstcapitalbank.co.mw")),
  )

  val moneyApps = setOf(
    "mw.co.tnm.topup.tnmsmartapp", // TNM Smart App, which includes Mpamba
    "com.airtel.africa.selfcare", // My Airtel
    "com.mode.nbm.ui", // Mo626 Digital+
    "com.edgetech.edgemobile.fdh", // FDH Bank
    "com.fdh.mobile.qrpay",
    "com.fdh.services",
    "mw.banknbsplcob.ib", // NBS Bank
    "com.sbg.mobile.phone", // Standard Bank / Stanbic Bank
    "com.firstcapital.app", // First Capital Bank
  )

  /** For the safe test only. The .example ending is reserved, so it can never belong to anyone. */
  const val TEST_LINK = "https://airtel-money.tcheru-test.example/verify"

  /** Package names of confirmed scam apps. Empty until we have a source we trust. */
  val badApps = emptySet<String>()

  /** Google Play and the stores that come with phones sold in Malawi. */
  val stores = setOf(
    "com.android.vending", "com.sec.android.app.samsungapps", "com.huawei.appmarket",
    "com.xiaomi.mipicks", "com.transsnet.store", "com.heytap.market", "com.oppo.market", "com.vivo.appstore",
  )
}
