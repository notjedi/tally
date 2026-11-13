"""Picks a default sub-category for catalog merchants where it's obvious (Swiggy → Food › Delivery).

Used by fetch_logos.py when it writes the in-app catalog. Ids match SeedDefaults.DEFAULT_SUBCATEGORIES.
Rules are checked in order against the merchant's key, name and domain; first match wins.
No match = the merchant keeps its main category.
"""
import re

# (main category, sub id, pattern over "key name domain", lower-case)
RULES = [
    ("cat_food", "cat_food_delivery", r"\b(swiggy|zomato|eatsure|box8|faasos|freshmenu|eatfit|magicpin|dunzo)\b"),
    ("cat_food", "cat_food_coffee_and_snacks", r"coffee|cafe|caf[eé]|chai|tea|starbucks|barista|bakery|bakingo|cake|donut|waffle|ice ?cream|cream ?stone|naturals|baskin|havmor|vadilal|kwality|ibaco|hocco|sweets|keventers|tim hortons|dunkin|krispy|theobroma|monginis|chitale"),
    ("cat_food", "cat_food_restaurants", r".*"),
    ("cat_groceries", "cat_groceries_quick_commerce", r"\b(blinkit|zepto|instamart|bb now|swiggy instamart|flipkart minutes|jiomart express)\b"),
    ("cat_groceries", "cat_groceries_meat_and_dairy", r"licious|freshtohome|tendercuts|fipola|meat|chicken|milk|dairy|amul|aavin|nandini|milma|verka|heritage|akshayakalpa|sid'?s farm|country delight|milky mist|mother dairy"),
    ("cat_groceries", "cat_groceries_supermarket", r".*"),
    ("cat_transport", "cat_transport_fuel", r"indian ?oil|iocl|bharat petro|bpcl|hp petrol|hpcl|shell|nayara|jio-?bp|fuel|petrol"),
    ("cat_transport", "cat_transport_cabs_and_autos", r"\b(uber|ola|rapido|namma yatri|blusmart|meru|indrive|bolt|grab|careem|lyft|quick ?ride|gozo)\b|cabs?\b"),
    ("cat_transport", "cat_transport_metro_and_bus", r"metro|\bbest\b|bmtc|ksrtc|tnstc|msrtc|apsrtc|tgsrtc|gsrtc|chalo|bus\b|rail ?connect|mumbai one"),
    ("cat_transport", "cat_transport_parking_and_tolls", r"fastag|toll|nhai|ihmcl|parking|park\+"),
    ("cat_shopping", "cat_shopping_electronics", r"croma|reliance digital|vijay sales|poorvika|sangeetha mobiles|bajaj electronics|big c|lot mobiles|apple|samsung|oneplus|xiaomi|realme|vivo|oppo|nothing|motorola|boat|noise|fire-?boltt|dell|hp\b|lenovo|asus|sony|lg\b|philips|dyson|havells|mi\b"),
    ("cat_shopping", "cat_shopping_home_and_kitchen", r"ikea|pepperfry|urban ladder|hometown|home centre|godrej interio|nilkamal|wakefit|sleep company|duroflex|bombay dyeing|borosil|wonderchef|prestige|chumbak|livspace|asian paints"),
    ("cat_shopping", "cat_shopping_clothes", r"myntra|ajio|zudio|westside|pantaloons|max fashion|lifestyle|trends|h&m|h and m|zara|uniqlo|levi|allen solly|van heusen|louis philippe|peter england|raymond|manyavar|fabindia|biba|w for woman|libas|souled store|snitch|bewakoof|jockey|zivame|clovia|nike|adidas|puma|bata|woodland|campus|metro shoes|mochi|red tape|liberty|relaxo|crocs|skechers|reebok|asics|new balance|clarks|us polo|jack & jones|vero moda|only|pepe|spykar|blackberrys|rare rabbit|mufti|monte carlo|tommy|calvin|mango|shein|wildcraft|nalli|chennai silks|kumaran|pothys|taneira|soch|global desi|aurelia|v-?mart"),
    ("cat_bills", "cat_bills_electricity", r"electric|power|vidyut|bijli|bescom|bses|tneb|tangedco|tnpdcl|msedcl|mahadiscom|uppcl|pvvnl|dvvnl|kseb|cesc|wbsedcl|tgspdcl|tgnpdcl|apspdcl|apepdcl|dgvcl|mgvcl|ugvcl|pgvcl|cspdcl|jvvnl|uhbvn|dhbvn|pspcl|upcl|apdcl|nbpdcl|sbpdcl|tpcodl|mpcz|torrent|adani electricity|tata power"),
    ("cat_bills", "cat_bills_mobile", r"\b(jio|airtel|vi|vodafone|bsnl|mtnl)\b(?!.*(fiber|fibre|broadband|xstream|payments|tv|dth))"),
    ("cat_bills", "cat_bills_internet", r"fiber|fibre|broadband|act\b|hathway|excitel|tikona|you broadband|spectra|asianet|alliance|railwire|gtpl"),
    ("cat_bills", "cat_bills_gas", r"\bgas\b|indane|bharatgas|hp gas|igl|indraprastha|mahanagar|mgl|adani total|gail|gujarat gas|torrent gas"),
    ("cat_bills", "cat_bills_water", r"water|jal board|bwssb|hmwssb|metrowater|cmwssb"),
    ("cat_bills", "cat_bills_dth", r"tata play(?! binge)|dish ?tv|d2h|sun direct|airtel digital tv|dth"),
    ("cat_entertainment", "cat_entertainment_movies_and_events", r"bookmyshow|pvr|inox|cinepolis|cin[eé]polis|miraj|ags cinemas|district|ticketnew|paytm insider|insider|wonderla|imagica|essel|ramoji|cinema"),
    ("cat_entertainment", "cat_entertainment_games", r"game|steam|playstation|xbox|nintendo|epic games|riot|valorant|roblox|minecraft|supercell|call of duty|battlegrounds|\bea\b"),
    ("cat_entertainment", "cat_entertainment_subscriptions", r".*"),
    ("cat_health", "cat_health_pharmacy", r"pharm|1mg|netmeds|medplus|apollo 24|truemeds|wellness forever|frank ross|davaindia|medicine|chemist"),
    ("cat_health", "cat_health_lab_tests", r"\blabs?\b|pathlabs|diagnost|thyrocare|healthians|redcliffe|metropolis|agilus|srl|pathkind|suburban|neuberg|vijaya|aarthi|orange health"),
    ("cat_health", "cat_health_fitness", r"cult|fitness|gym|healthifyme|fittr|ultrahuman|habuild|anytime|gold'?s|strava"),
    ("cat_health", "cat_health_doctor", r".*"),
    ("cat_travel", "cat_travel_trains", r"irctc|confirmtkt|railyatri|ixigo trains|trainline|eurail"),
    ("cat_travel", "cat_travel_hotels", r"oyo|treebo|fabhotels|taj|marriott|hilton|hyatt|ihg|accor|radisson|itc hotels|lemon tree|ginger|oberoi|leela|airbnb|booking\.com|agoda|zostel|hostelworld|club mahindra|sterling|hotel|stays?\b"),
    ("cat_travel", "cat_travel_flights", r"indigo|air india|akasa|spicejet|vistara|emirates|qatar|etihad|singapore air|lufthansa|british air|turkish|airasia|flydubai|air arabia|thai|malaysia|cathay|oman air|srilankan|united|virgin|klm|air france|scoot|vietjet|airline|airways|flight"),
    ("cat_investments", "cat_investments_crypto", r"coindcx|coinswitch|wazirx|mudrex|binance|bitbns|zebpay|crypto|bitcoin"),
    ("cat_investments", "cat_investments_fds", r"stable money|wint wealth|jiraaf|grip|goldenpi|\bfd\b|fixed deposit|bondbazaar|indiabonds"),
    ("cat_investments", "cat_investments_gold", r"gold|safegold|mmtc|augmont|jar\b"),
    ("cat_investments", "cat_investments_mutual_funds", r"mutual|\bmf\b|\bamc\b|coin by zerodha|kuvera|et money|paytm money|groww mf|cams|kfintech|mf central|nps|protean|smallcase|fund house|parag parikh|asset management|investment managers"),
    ("cat_investments", "cat_investments_stocks", r".*"),
]


def subcategory_for(m: dict) -> str:
    """The catalog category for a merchant: a sub-category id when a rule matches, else its main category."""
    text = f"{m['key'].replace('_', ' ')} {m['name']} {m['domain']}".lower()
    for main, sub, pattern in RULES:
        if m["category"] == main and re.search(pattern, text):
            return sub
    return m["category"]
