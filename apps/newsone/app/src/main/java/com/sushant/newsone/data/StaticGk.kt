package com.sushant.newsone.data

import java.util.Locale

/**
 * Built-in static GK shown under a note when a keyword matches (no AI). Only stable facts — founding years,
 * headquarters, capitals — never current office holders, which change. Updated with new app versions.
 */
object StaticGk {
    private data class Entry(val keys: List<String>, val facts: List<String>)

    private val entries = listOf(
        Entry(listOf("reserve bank", "rbi"), listOf("RBI was set up on 1 April 1935 under the RBI Act, 1934", "Headquarters: Mumbai · nationalised in 1949", "The repo rate is decided by the 6-member Monetary Policy Committee")),
        Entry(listOf("sebi"), listOf("SEBI was set up in 1988 and got statutory powers in 1992", "Headquarters: Mumbai")),
        Entry(listOf("nabard"), listOf("NABARD was set up on 12 July 1982", "Headquarters: Mumbai")),
        Entry(listOf("sidbi"), listOf("SIDBI was set up in 1990", "Headquarters: Lucknow")),
        Entry(listOf("exim bank"), listOf("EXIM Bank was set up in 1982", "Headquarters: Mumbai")),
        Entry(listOf("npci", "upi"), listOf("NPCI was set up in 2008 by RBI and the Indian Banks' Association", "UPI was launched in 2016 · NPCI headquarters: Mumbai")),
        Entry(listOf("irdai"), listOf("IRDAI was set up in 1999", "Headquarters: Hyderabad")),
        Entry(listOf("pfrda"), listOf("PFRDA was set up in 2003 and became statutory in 2014", "Headquarters: New Delhi")),
        Entry(listOf("niti aayog"), listOf("NITI Aayog replaced the Planning Commission on 1 January 2015", "Chairperson: the Prime Minister")),
        Entry(listOf("election commission"), listOf("Election Commission of India was set up on 25 January 1950 (National Voters' Day)", "Article 324 of the Constitution")),
        Entry(listOf("isro"), listOf("ISRO was set up in 1969", "Headquarters: Bengaluru")),
        Entry(listOf("drdo"), listOf("DRDO was set up in 1958", "Headquarters: New Delhi")),
        Entry(listOf("gst"), listOf("GST came into force on 1 July 2017 (101st Constitutional Amendment)", "GST Council: Article 279A")),
        Entry(listOf("finance commission"), listOf("Finance Commission: Article 280 of the Constitution", "Set up by the President every five years")),
        Entry(listOf("cag", "comptroller"), listOf("Comptroller and Auditor General: Article 148 of the Constitution")),
        Entry(listOf("united nations", " un "), listOf("UN was founded on 24 October 1945", "Headquarters: New York · 193 member states")),
        Entry(listOf("unesco"), listOf("UNESCO was founded in 1945", "Headquarters: Paris")),
        Entry(listOf("who ", "world health organization"), listOf("WHO was founded on 7 April 1948 (World Health Day)", "Headquarters: Geneva")),
        Entry(listOf("imf", "international monetary fund"), listOf("IMF was set up in 1944 at Bretton Woods", "Headquarters: Washington, D.C.")),
        Entry(listOf("world bank"), listOf("World Bank was set up in 1944 at Bretton Woods", "Headquarters: Washington, D.C.")),
        Entry(listOf("wto", "world trade organization"), listOf("WTO began on 1 January 1995", "Headquarters: Geneva")),
        Entry(listOf("asian development bank", "adb"), listOf("ADB was set up in 1966", "Headquarters: Manila (Mandaluyong), Philippines")),
        Entry(listOf("new development bank", "ndb"), listOf("New Development Bank was set up by BRICS in 2015", "Headquarters: Shanghai")),
        Entry(listOf("aiib"), listOf("AIIB began work in 2016", "Headquarters: Beijing")),
        Entry(listOf("brics"), listOf("BRICS: Brazil, Russia, India, China, South Africa, later joined by new members", "First summit: 2009, Yekaterinburg")),
        Entry(listOf("g20"), listOf("G20 was formed in 1999", "India held the G20 presidency in 2023 (New Delhi summit)")),
        Entry(listOf("saarc"), listOf("SAARC was founded on 8 December 1985", "Secretariat: Kathmandu")),
        Entry(listOf("asean"), listOf("ASEAN was founded on 8 August 1967", "Secretariat: Jakarta")),
        Entry(listOf("icc", "cricket council"), listOf("International Cricket Council headquarters: Dubai")),
        Entry(listOf("fifa"), listOf("FIFA was founded in 1904", "Headquarters: Zurich")),
        Entry(listOf("olympic", "ioc"), listOf("International Olympic Committee was founded in 1894", "Headquarters: Lausanne")),
        Entry(listOf("bcci"), listOf("BCCI was founded in 1928", "Headquarters: Mumbai")),
        Entry(listOf("bihar"), listOf("Bihar became a separate province on 22 March 1912 (Bihar Diwas)", "Capital: Patna · 38 districts", "Ancient seats of learning: Nalanda and Vikramshila")),
        Entry(listOf("bodh gaya", "mahabodhi"), listOf("Mahabodhi Temple, Bodh Gaya: UNESCO World Heritage Site since 2002")),
        Entry(listOf("nalanda"), listOf("Nalanda Mahavihara: UNESCO World Heritage Site since 2016", "Founded in the 5th century CE (Gupta period)")),
        Entry(listOf("padma"), listOf("Padma awards are announced on Republic Day eve", "Order: Padma Vibhushan, Padma Bhushan, Padma Shri")),
        Entry(listOf("bharat ratna"), listOf("Bharat Ratna, India's highest civilian award, was instituted in 1954")),
        Entry(listOf("ramsar"), listOf("Ramsar Convention on wetlands was signed in 1971 at Ramsar, Iran", "World Wetlands Day: 2 February")),
        Entry(listOf("tiger"), listOf("Project Tiger began in 1973", "International Tiger Day: 29 July")),
        Entry(listOf("supreme court"), listOf("Supreme Court of India was set up on 28 January 1950", "Article 124 of the Constitution")),
        Entry(listOf("lok sabha"), listOf("Lok Sabha: maximum strength 550 (Article 81)", "Speaker: Article 93")),
        Entry(listOf("rajya sabha"), listOf("Rajya Sabha: maximum strength 250 (Article 80)", "The Vice-President is its ex-officio Chairman")),
        Entry(listOf("panchayat"), listOf("Panchayati Raj: 73rd Constitutional Amendment, 1992", "National Panchayati Raj Day: 24 April")),
    )

    /** Up to 4 facts for a note's text. */
    fun forText(text: String): List<String> {
        val t = " " + text.lowercase(Locale.ROOT) + " "
        return entries.filter { e -> e.keys.any { it in t } }.flatMap { it.facts }.distinct().take(4)
    }
}
