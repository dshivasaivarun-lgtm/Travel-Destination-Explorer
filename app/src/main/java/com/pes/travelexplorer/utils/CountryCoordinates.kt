package com.pes.travelexplorer.utils

import org.osmdroid.util.GeoPoint

object CountryCoordinates {
    private val map = mapOf(
        "AFG" to GeoPoint(33.9391, 67.7100),
        "ALB" to GeoPoint(41.1533, 20.1683),
        "DZA" to GeoPoint(28.0339, 1.6596),
        "ARG" to GeoPoint(-38.4161, -63.6167),
        "AUS" to GeoPoint(-25.2744, 133.7751),
        "AUT" to GeoPoint(47.5162, 14.5501),
        "BGD" to GeoPoint(23.6850, 90.3563),
        "BEL" to GeoPoint(50.5039, 4.4699),
        "BRA" to GeoPoint(-14.2350, -51.9253),
        "CAN" to GeoPoint(56.1304, -106.3468),
        "CHL" to GeoPoint(-35.6751, -71.5430),
        "CHN" to GeoPoint(35.8617, 104.1954),
        "COL" to GeoPoint(4.5709, -74.2973),
        "CUB" to GeoPoint(21.5218, -77.7812),
        "DNK" to GeoPoint(56.2639, 9.5018),
        "EGY" to GeoPoint(26.8206, 30.8025),
        "FIN" to GeoPoint(61.9241, 25.7482),
        "FRA" to GeoPoint(46.2276, 2.2137),
        "DEU" to GeoPoint(51.1657, 10.4515),
        "GRC" to GeoPoint(39.0742, 21.8243),
        "IND" to GeoPoint(20.5937, 78.9629),
        "IDN" to GeoPoint(-0.7893, 113.9213),
        "IRN" to GeoPoint(32.4279, 53.6880),
        "IRQ" to GeoPoint(33.2232, 43.6793),
        "IRL" to GeoPoint(53.1424, -7.6921),
        "ISR" to GeoPoint(31.0461, 34.8516),
        "ITA" to GeoPoint(41.8719, 12.5674),
        "JPN" to GeoPoint(36.2048, 138.2529),
        "KEN" to GeoPoint(-0.0236, 37.9062),
        "MYS" to GeoPoint(4.2105, 101.9758),
        "MEX" to GeoPoint(23.6345, -102.5528),
        "MAR" to GeoPoint(31.7917, -7.0926),
        "NPL" to GeoPoint(28.3949, 84.1240),
        "NLD" to GeoPoint(52.1326, 5.2913),
        "NZL" to GeoPoint(-40.9006, 174.8860),
        "NGA" to GeoPoint(9.0820, 8.6753),
        "NOR" to GeoPoint(60.4720, 8.4689),
        "PAK" to GeoPoint(30.3753, 69.3451),
        "PER" to GeoPoint(-9.1900, -75.0152),
        "PHL" to GeoPoint(12.8797, 121.7740),
        "POL" to GeoPoint(51.9194, 19.1451),
        "PRT" to GeoPoint(39.3999, -8.2245),
        "RUS" to GeoPoint(61.5240, 105.3188),
        "SAU" to GeoPoint(23.8859, 45.0792),
        "SGP" to GeoPoint(1.3521, 103.8198),
        "ZAF" to GeoPoint(-30.5595, 22.9375),
        "KOR" to GeoPoint(35.9078, 127.7669),
        "ESP" to GeoPoint(40.4637, -3.7492),
        "LKA" to GeoPoint(7.8731, 80.7718),
        "SWE" to GeoPoint(60.1282, 18.6435),
        "CHE" to GeoPoint(46.8182, 8.2275),
        "THA" to GeoPoint(15.8700, 100.9925),
        "TUR" to GeoPoint(38.9637, 35.2433),
        "UKR" to GeoPoint(48.3794, 31.1656),
        "ARE" to GeoPoint(23.4241, 53.8478),
        "GBR" to GeoPoint(55.3781, -3.4360),
        "USA" to GeoPoint(37.0902, -95.7129),
        "VNM" to GeoPoint(14.0583, 108.2779)
    )

    fun getCoordinates(cca3: String?): GeoPoint {
        if (cca3.isNullOrBlank()) return GeoPoint(20.0, 10.0)
        return map[cca3.uppercase()] ?: GeoPoint(20.0, 10.0)
    }
}
