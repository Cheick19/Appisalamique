package app.rafiq.domain

import java.text.Normalizer
import java.time.ZoneId

/** Villes intégrées, pour choisir un lieu sans réseau ni localisation. */
object Cities {
    val all: List<Place> by lazy {
        RAW.trim().lines().map { line ->
            val (name, country, lat, lon, zone) = line.trim().split("|")
            Place(name, country, lat.toDouble(), lon.toDouble(), ZoneId.of(zone))
        }.sortedBy { fold(it.name) }
    }

    val default get() = Place("Paris", "FR", 48.8566, 2.3522, ZoneId.of("Europe/Paris"))

    fun search(query: String): List<Place> {
        val q = fold(query.trim())
        return all.filter { fold(it.name).contains(q) }
    }

    private fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "").replace('-', ' ').lowercase()

    private const val RAW = """
Paris|FR|48.8566|2.3522|Europe/Paris
Marseille|FR|43.2965|5.3698|Europe/Paris
Lyon|FR|45.7640|4.8357|Europe/Paris
Toulouse|FR|43.6047|1.4442|Europe/Paris
Nice|FR|43.7102|7.2620|Europe/Paris
Nantes|FR|47.2184|-1.5536|Europe/Paris
Strasbourg|FR|48.5734|7.7521|Europe/Paris
Montpellier|FR|43.6108|3.8767|Europe/Paris
Bordeaux|FR|44.8378|-0.5792|Europe/Paris
Lille|FR|50.6292|3.0573|Europe/Paris
Rennes|FR|48.1173|-1.6778|Europe/Paris
Reims|FR|49.2583|4.0317|Europe/Paris
Le Havre|FR|49.4944|0.1079|Europe/Paris
Saint-Étienne|FR|45.4397|4.3872|Europe/Paris
Grenoble|FR|45.1885|5.7245|Europe/Paris
Dijon|FR|47.3220|5.0415|Europe/Paris
Rouen|FR|49.4432|1.0993|Europe/Paris
Mulhouse|FR|47.7508|7.3359|Europe/Paris
Saint-Denis (La Réunion)|RE|-20.8789|55.4481|Indian/Reunion
Mamoudzou|YT|-12.7806|45.2278|Indian/Mayotte
Bruxelles|BE|50.8503|4.3517|Europe/Brussels
Anvers|BE|51.2194|4.4025|Europe/Brussels
Liège|BE|50.6326|5.5797|Europe/Brussels
Charleroi|BE|50.4108|4.4446|Europe/Brussels
Genève|CH|46.2044|6.1432|Europe/Zurich
Lausanne|CH|46.5197|6.6323|Europe/Zurich
Zurich|CH|47.3769|8.5417|Europe/Zurich
Luxembourg|LU|49.6116|6.1319|Europe/Luxembourg
Amsterdam|NL|52.3676|4.9041|Europe/Amsterdam
Londres|GB|51.5074|-0.1278|Europe/London
Berlin|DE|52.5200|13.4050|Europe/Berlin
Madrid|ES|40.4168|-3.7038|Europe/Madrid
Barcelone|ES|41.3874|2.1686|Europe/Madrid
Rome|IT|41.9028|12.4964|Europe/Rome
Milan|IT|45.4642|9.1900|Europe/Rome
Montréal|CA|45.5019|-73.5674|America/Toronto
Québec|CA|46.8139|-71.2080|America/Toronto
Ottawa|CA|45.4215|-75.6972|America/Toronto
Toronto|CA|43.6532|-79.3832|America/Toronto
New York|US|40.7128|-74.0060|America/New_York
Casablanca|MA|33.5731|-7.5898|Africa/Casablanca
Rabat|MA|34.0209|-6.8416|Africa/Casablanca
Fès|MA|34.0181|-5.0078|Africa/Casablanca
Marrakech|MA|31.6295|-7.9811|Africa/Casablanca
Tanger|MA|35.7595|-5.8340|Africa/Casablanca
Agadir|MA|30.4278|-9.5981|Africa/Casablanca
Oujda|MA|34.6814|-1.9086|Africa/Casablanca
Alger|DZ|36.7538|3.0588|Africa/Algiers
Oran|DZ|35.6971|-0.6308|Africa/Algiers
Constantine|DZ|36.3650|6.6147|Africa/Algiers
Annaba|DZ|36.9000|7.7667|Africa/Algiers
Tunis|TN|36.8065|10.1815|Africa/Tunis
Sfax|TN|34.7406|10.7603|Africa/Tunis
Sousse|TN|35.8256|10.6370|Africa/Tunis
Tripoli|LY|32.8872|13.1913|Africa/Tripoli
Le Caire|EG|30.0444|31.2357|Africa/Cairo
Alexandrie|EG|31.2001|29.9187|Africa/Cairo
Nouakchott|MR|18.0735|-15.9582|Africa/Nouakchott
Dakar|SN|14.7167|-17.4677|Africa/Dakar
Thiès|SN|14.7910|-16.9359|Africa/Dakar
Touba|SN|14.8500|-15.8833|Africa/Dakar
Saint-Louis|SN|16.0179|-16.4896|Africa/Dakar
Ziguinchor|SN|12.5681|-16.2733|Africa/Dakar
Banjul|GM|13.4549|-16.5790|Africa/Banjul
Bissau|GW|11.8636|-15.5977|Africa/Bissau
Bamako|ML|12.6392|-8.0029|Africa/Bamako
Sikasso|ML|11.3176|-5.6665|Africa/Bamako
Kayes|ML|14.4469|-11.4445|Africa/Bamako
Ségou|ML|13.4317|-6.2157|Africa/Bamako
Tombouctou|ML|16.7666|-3.0026|Africa/Bamako
Gao|ML|16.2717|-0.0447|Africa/Bamako
Conakry|GN|9.6412|-13.5784|Africa/Conakry
Kankan|GN|10.3854|-9.3057|Africa/Conakry
Freetown|SL|8.4657|-13.2317|Africa/Freetown
Abidjan|CI|5.3600|-4.0083|Africa/Abidjan
Bouaké|CI|7.6906|-5.0303|Africa/Abidjan
Korhogo|CI|9.4580|-5.6296|Africa/Abidjan
Ouagadougou|BF|12.3714|-1.5197|Africa/Ouagadougou
Bobo-Dioulasso|BF|11.1771|-4.2979|Africa/Ouagadougou
Accra|GH|5.6037|-0.1870|Africa/Accra
Lomé|TG|6.1725|1.2314|Africa/Lome
Cotonou|BJ|6.3703|2.3912|Africa/Porto-Novo
Niamey|NE|13.5116|2.1254|Africa/Niamey
Lagos|NG|6.5244|3.3792|Africa/Lagos
Kano|NG|12.0022|8.5920|Africa/Lagos
Abuja|NG|9.0765|7.3986|Africa/Lagos
N'Djaména|TD|12.1348|15.0557|Africa/Ndjamena
Yaoundé|CM|3.8480|11.5021|Africa/Douala
Douala|CM|4.0511|9.7679|Africa/Douala
Libreville|GA|0.4162|9.4673|Africa/Libreville
Kinshasa|CD|-4.4419|15.2663|Africa/Kinshasa
Khartoum|SD|15.5007|32.5599|Africa/Khartoum
Djibouti|DJ|11.5721|43.1456|Africa/Djibouti
Moroni|KM|-11.7172|43.2473|Indian/Comoro
Nairobi|KE|-1.2921|36.8219|Africa/Nairobi
Antananarivo|MG|-18.8792|47.5079|Indian/Antananarivo
La Mecque|SA|21.4225|39.8262|Asia/Riyadh
Médine|SA|24.4672|39.6111|Asia/Riyadh
Riyad|SA|24.7136|46.6753|Asia/Riyadh
Djeddah|SA|21.4858|39.1925|Asia/Riyadh
Dubaï|AE|25.2048|55.2708|Asia/Dubai
Doha|QA|25.2854|51.5310|Asia/Qatar
Koweït|KW|29.3759|47.9774|Asia/Kuwait
Jérusalem|PS|31.7683|35.2137|Asia/Jerusalem
Amman|JO|31.9454|35.9284|Asia/Amman
Beyrouth|LB|33.8938|35.5018|Asia/Beirut
Damas|SY|33.5138|36.2765|Asia/Damascus
Bagdad|IQ|33.3152|44.3661|Asia/Baghdad
Istanbul|TR|41.0082|28.9784|Europe/Istanbul
Ankara|TR|39.9334|32.8597|Europe/Istanbul
Karachi|PK|24.8607|67.0011|Asia/Karachi
Jakarta|ID|-6.2088|106.8456|Asia/Jakarta
Kuala Lumpur|MY|3.1390|101.6869|Asia/Kuala_Lumpur
"""
}
