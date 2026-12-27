package mw.tcheru.guards

/**
 * Every sentence a warning can show, in English and Chichewa.
 * The Chichewa is a first draft and must be checked by a fluent speaker before release.
 */
object Texts {
  private val all: Map<String, Pair<String, String>> = mapOf(
    // Links
    "link_unreadable" to ("This link is broken or hides where it goes" to "Linki iyi ndi yolakwika kapena ikubisa komwe ikupita"),
    "link_copies" to ("It uses the name %s, but it is not their website" to "Ikugwiritsa ntchito dzina la %s, koma si tsamba lawo"),
    "link_disguised" to ("The link is written to hide where it really goes" to "Linki iyi yalembedwa mobisa komwe ikupita"),
    "link_ip" to ("It goes to a bare number, not a named website" to "Ikupita ku nambala chabe, osati tsamba lodziwika"),
    "link_letters" to ("It uses unusual letters that can copy another name" to "Ili ndi zilembo zachilendo zomwe zingatengere dzina lina"),
    "link_apk" to ("It downloads an app from outside the Play Store" to "Ikutsitsa pulogalamu yosachokera ku Play Store"),
    "link_short" to ("It is a shortened link" to "Ndi linki yofupikitsidwa"),
    "link_http" to ("The connection is not private" to "Kulumikizana kwake si kwachinsinsi"),
    "link_listed" to ("This site is on our list of scam sites" to "Tsambali lili pa mndandanda wathu wa masamba achinyengo"),
    // Messages
    "msg_secret" to ("It asks for a PIN, password or code" to "Ukufunsa PIN, password kapena khodi"),
    "msg_reversal" to ("It says money was sent by mistake or asks for it back" to "Ukunena kuti ndalama zatumizidwa molakwika kapena mubweze"),
    "msg_prize" to ("It says you won a prize" to "Ukunena kuti mwapambana mphoto"),
    "msg_job" to ("It asks for a fee to get a job" to "Ukufuna ndalama kuti mupeze ntchito"),
    // Apps
    "app_listed" to ("This app is on our list of scam apps" to "Pulogalamuyi ili pa mndandanda wa mapulogalamu achinyengo"),
    "app_copies" to ("It uses the name %s but did not come from the Play Store" to "Ikugwiritsa ntchito dzina la %s koma sinachokere ku Play Store"),
    "app_outside" to ("It did not come from the Play Store" to "Sinachokere ku Play Store"),
    "app_screen" to ("It can ask to read everything on your screen" to "Ikhoza kupempha kuwerenga zonse pa sikirini yanu"),
    "app_notifications" to ("It can ask to read your notifications" to "Ikhoza kupempha kuwerenga zidziwitso zanu"),
    "app_sms" to ("It can ask to read your SMS messages, including codes" to "Ikhoza kupempha kuwerenga ma SMS anu, kuphatikizapo makhodi"),
    "app_admin" to ("It can ask to control this phone" to "Ikhoza kupempha kulamulira foni ino"),
    "app_over" to ("It can ask to show things on top of other apps" to "Ikhoza kupempha kuonetsa zinthu pamwamba pa mapulogalamu ena"),
    "app_installs" to ("It can ask to install other apps" to "Ikhoza kupempha kuika mapulogalamu ena"),
    // Calls
    "call_reported" to ("You are on a call with a reported number" to "Muli pa foni ndi nambala yomwe yanenezedwa"),
    "call_unknown" to ("You are on a call with a number you have not saved" to "Muli pa foni ndi nambala yomwe simunasunge"),
    "call_ringing" to ("Incoming call" to "Foni ikubwera"),
    "call_red" to ("Reported for scams" to "Yanenezedwa zachinyengo"),
    "call_amber" to ("Be careful with this number" to "Samalani ndi nambala iyi"),
    "call_grey" to ("Unknown number" to "Nambala yosadziwika"),
    "call_green" to ("Verified number" to "Nambala yotsimikizika"),
    "call_mine" to ("You reported this number" to "Munaneneza nambala iyi"),
    "call_hidden" to ("Hidden number" to "Nambala yobisika"),
    "never_share" to ("Never share your PIN or codes" to "Musauze aliyense PIN kapena makhodi anu"),
    "decline" to ("Decline" to "Kanani"),
    "close" to ("Close" to "Tsekani"),
    "after_title" to ("What did they want?" to "Amafuna chiyani?"),
    "after_money" to ("Money" to "Ndalama"),
    "after_pin" to ("PIN or code" to "PIN kapena khodi"),
    "after_job" to ("Job offer" to "Ntchito"),
    "after_prize" to ("Prize" to "Mphoto"),
    "after_normal" to ("Normal call" to "Foni wamba"),
    "after_saved" to ("Reported. We will warn you if they call again." to "Mwaneneza. Tidzakuchenjezani akadzaimbanso."),
    // Stop screen
    "stop" to ("STOP" to "IMANI"),
    "stop_sub" to ("This looks like a scam" to "Izi zikuoneka ngati zachinyengo"),
    "stop_opened" to ("You just opened %s" to "Mwangotsegula %s"),
    "stop_risky" to ("You installed a risky app: %s" to "Mwaika pulogalamu yoopsa: %s"),
    "stop_red" to ("A dangerous app is on this phone: %s" to "Pulogalamu yoopsa ili pa foni ino: %s"),
    "stop_test" to ("This is a test. Nothing is wrong." to "Uku ndi kuyesa. Palibe vuto."),
    "hang_up" to ("Hang up now" to "Dulani foni tsopano"),
    "hang_up_self" to ("Hang up from your phone's call screen" to "Dulani foni pa sikirini ya foni yanu"),
    "call_contact" to ("Call my contact" to "Imbirani munthu wanga"),
    "leave" to ("Leave this app" to "Tulukani mu pulogalamuyi"),
    "wait" to ("Wait 60 seconds" to "Dikirani masekondi 60"),
    "waiting" to ("Take a moment: %s" to "Ganizani kaye: %s"),
    "stop_close" to ("Close this warning" to "Tsekani chenjezoli"),
    "remove_app" to ("Remove app" to "Chotsani pulogalamu"),
    "read_aloud" to ("Read aloud" to "Werengani mokweza"),
    "reminder" to ("You are on a call with a stranger. Never share your PIN or codes." to "Muli pa foni ndi munthu wosadziwika. Musauze aliyense PIN kapena makhodi."),
    // Cards
    "checking" to ("Checking this link" to "Tikuona linki iyi"),
    "link_amber" to ("Suspicious link" to "Linki yokayikitsa"),
    "link_red" to ("Dangerous link" to "Linki yoopsa"),
    "go_back" to ("Go back" to "Bwererani"),
    "open_anyway" to ("Open anyway" to "Tsegulani basi"),
    "no_browser" to ("No browser was found on this phone" to "Palibe browser pa foni ino"),
    "share_red" to ("This looks like a scam" to "Izi zikuoneka ngati zachinyengo"),
    "share_amber" to ("This looks suspicious" to "Izi ndi zokayikitsa"),
    "share_grey" to ("We found no known scam signs" to "Sitinapeze zizindikiro zachinyengo"),
    "share_grey_sub" to ("That does not prove it is safe." to "Izi sizitanthauza kuti ndi zotetezeka."),
    "share_green" to ("This is an official website" to "Ili ndi tsamba lovomerezeka"),
    "share_empty" to ("There was no text to check. Share a message, link or number." to "Panalibe mawu oti tione. Tumizani uthenga, linki kapena nambala."),
    "share_next" to ("Do not reply, pay or open links in it. Call the company on the number you already know." to "Musayankhe, musalipire, musatsegule malinki. Imbirani kampaniyo pa nambala yomwe mumadziwa kale."),
    "share_number" to ("%s has been reported" to "%s inanenezedwa"),
    // Notifications
    "protected" to ("Protected" to "Mwatetezedwa"),
    "protected_sub" to ("Tcheru will speak up if something looks wrong" to "Tcheru adzakuuzani ngati china chake chalakwika"),
    "off" to ("Protection is off: tap to fix" to "Chitetezo chazima: dinani kuti mukonze"),
    "risky_title" to ("%s looks suspicious" to "%s ikuoneka yokayikitsa"),
    "risky_red" to ("%s is dangerous" to "%s ndi yoopsa"),
    "chan_status" to ("Protection status" to "Momwe chitetezo chilili"),
    "chan_alerts" to ("Warnings" to "Machenjezo"),
  )

  val keys get() = all.keys

  fun get(lang: String, key: String, arg: String = ""): String {
    val pair = all[key] ?: return key
    return (if (lang == "ny") pair.second else pair.first).replace("%s", arg)
  }
}
