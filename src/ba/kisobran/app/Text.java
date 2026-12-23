package ba.kisobran.app;

import java.util.Locale;

/** Svi tekstovi aplikacije. Redoslijed u svakom jeziku mora pratiti K; to provjerava TextTest. */
final class Text {
    enum K {
        YES, MAYBE, NO, TAKE, TAKE_SNOW, TAKE_MAYBE, NOT_NEEDED,
        CHANCE, AMOUNT, TEMP, RANGE, WIND,
        CHECKING, WHERE, NO_LOCATION, UNKNOWN, NO_INTERNET, SERVICE_DOWN, SOURCE,
        YOUR_LOCATION, MY_LOCATION, REFRESH,
        ADD_PLACE, EXAMPLE, REMOVE_HINT, SEARCH, CANCEL, SEARCHING, NOT_FOUND, NOT_FOUND_LONG,
        PICK_TO_SEE, PICK_CITY, REMOVE_Q, REMOVE,
        NOTIFICATION, BELL_AT, BELL_OFF, BELL_ALLOW, NO_PLACES, CHANGE_TIME, SUDDEN, TRY_NOW,
        TURN_OFF, CHOOSE_PLACES, BACKGROUND, NOTIFY_FOR, DONE,
        OPEN_APP, CHOOSE_IN_MENU, FAILED, WEATHER_CHANGED, LANGUAGE,
        THEME, SKY, SUNSET, NATURE, MIDNIGHT,
        ICONS, COLORS, CHARACTERS, FLAT, LINES,
        CLEAR, PARTLY, CLOUDY, FOG, DRIZZLE, RAIN, HEAVY_RAIN, FREEZING, SNOW, HEAVY_SNOW,
        THUNDER, HAIL, BLIZZARD, NO_USE,
        UPDATE, UPDATE_HOW, DOWNLOAD, LATER
    }

    static final String DEFAULT = "en";
    static final String[] CODES = {"en", "sr", "ro", "zh", "zh-TW", "hi", "es", "ar", "fr", "pt", "ru", "de", "it", "kk"};
    static final String[] NAMES = {"English", "Srpski", "Română", "中文（简体）", "中文（台灣）", "हिन्दी",
            "Español", "العربية", "Français", "Português", "Русский", "Deutsch", "Italiano", "Қазақша"};
    /** Drzave za zastavice; portugalski prevod je brazilski. */
    private static final String[] COUNTRIES = {"GB", "RS", "RO", "CN", "TW", "IN", "ES", "SA", "FR", "BR", "RU", "DE", "IT", "KZ"};

    /** Zastavica i ime svakog jezika, za izbor. */
    static String[] choices() {
        String[] out = new String[NAMES.length];
        for (int i = 0; i < out.length; i++) {
            StringBuilder s = new StringBuilder();
            for (char c : COUNTRIES[i].toCharArray()) s.appendCodePoint(0x1F1E6 + c - 'A');
            // Oznaka smjera drzi zastavicu lijevo i uz arapsko ime.
            out[i] = "\u200E" + s + "   " + NAMES[i];
        }
        return out;
    }

    static final String[][] ALL = {
        { // en
            "YES", "MAYBE", "NO", "Take an umbrella", "It will snow, take an umbrella",
            "Take one just in case", "You don't need an umbrella today",
            "Chance of precipitation: %d%%", "Amount: %s mm",
            "Temperature: %s °C", "%d to %d", "Strong wind, a raincoat is better",
            "Checking the forecast", "Where are you?", "I can't find your location. Add a city with + above",
            "I don't know", "Check your internet and try again",
            "The forecast service is down, try again later", "Source: %s",
            "Your location", "My location", "Refresh",
            "Add a place", "e.g. London", "To remove a place, press and hold it in the list.", "Search", "Cancel",
            "Searching: %s", "Not found", "I can't find that city",
            "Choose a city to see the forecast", "Choose a city", "Remove %s?", "Remove",
            "Notification", "Notification at %s", "Notification off", "Allow notifications",
            "No places selected", "Change time", "Sudden changes during the day: %s", "Try it now",
            "Turn off all", "Choose places", "Allow background activity", "Notify me for", "Done",
            "Open the app so I can find your location", "Choose them in the notification menu",
            "I couldn't check the forecast for all places", "%s: weather change", "Language",
            "Theme", "Sky", "Sunset", "Nature", "Midnight",
            "Icons", "Colors", "Characters", "Colorful", "Lines",
            "Clear", "Partly cloudy", "Cloudy", "Fog", "Drizzle", "Rain",
            "Heavy rain", "Freezing rain", "Snow", "Heavy snow", "Thunderstorm", "Thunderstorm with hail",
            "Blizzard", "An umbrella won't help, dress warmly",
            "UmmBrella %s is available", "Download the new version, then open the file to install it.", "Download", "Later"
        },
        { // sr
            "DA", "MOŽDA", "NE", "Ponesi kišobran", "Pada snijeg, ponesi kišobran",
            "Ponesi ga za svaki slučaj", "Danas ti ne treba kišobran",
            "Vjerovatnoća padavina: %d %%", "Količina: %s mm",
            "Temperatura: %s °C", "%d do %d", "Jak vjetar, bolja je kabanica",
            "Provjeravam prognozu", "Gdje si?", "Ne mogu da nađem lokaciju. Dodaj grad na + gore",
            "Ne znam", "Provjeri internet pa pokušaj ponovo",
            "Servis za prognozu trenutno ne radi, pokušaj kasnije", "Izvor: %s",
            "Tvoja lokacija", "Moja lokacija", "Osvježi",
            "Dodaj mjesto", "npr. Banja Luka", "Mjesto uklanjaš dugim pritiskom u spisku mjesta.", "Traži", "Odustani",
            "Tražim: %s", "Nema ga", "Ne mogu da nađem taj grad",
            "Izaberi grad da vidim prognozu", "Izaberi grad", "Ukloniti %s?", "Ukloni",
            "Obavještenje", "Obavještenje u %s", "Obavještenje isključeno", "Dozvoli obavještenja",
            "Nema izabranih mjesta", "Promijeni vrijeme", "Nagle promjene preko dana: %s", "Isprobaj odmah",
            "Isključi sve", "Izaberi mjesta", "Dozvoli rad u pozadini", "Obavještenja za", "Gotovo",
            "Otvori aplikaciju da odredim mjesto", "Izaberi ih u meniju za obavještenja",
            "Nisam uspio provjeriti prognozu za sva mjesta", "%s: promjena vremena", "Jezik",
            "Tema", "Nebo", "Zalazak", "Priroda", "Ponoć",
            "Ikonice", "Boje", "Likovi", "U boji", "Linije",
            "Vedro", "Djelimično oblačno", "Oblačno", "Magla", "Rosulja", "Kiša",
            "Jaka kiša", "Ledena kiša", "Snijeg", "Jak snijeg", "Grmljavina", "Grmljavina s gradom",
            "Mećava", "Kišobran ne pomaže, obuci se toplo",
            "Dostupna je UmmBrella %s", "Preuzmi novu verziju, pa otvori fajl da je instaliraš.", "Preuzmi", "Kasnije"
        },
        { // ro
            "DA", "POATE", "NU", "Ia umbrela", "Va ninge, ia umbrela",
            "Ia-o pentru orice eventualitate", "Azi nu ai nevoie de umbrelă",
            "Probabilitate de precipitații: %d%%", "Cantitate: %s mm",
            "Temperatura: %s °C", "%d până la %d", "Vânt puternic, mai bine o pelerină de ploaie",
            "Verific prognoza", "Unde ești?", "Nu îți găsesc locația. Adaugă un oraș cu + de sus",
            "Nu știu", "Verifică internetul și încearcă din nou",
            "Serviciul de prognoză nu funcționează acum, încearcă mai târziu", "Sursa: %s",
            "Locația ta", "Locația mea", "Actualizează",
            "Adaugă un loc", "de ex. București", "Ca să ștergi un loc, ține apăsat pe el în listă.", "Caută", "Anulează",
            "Caut: %s", "Negăsit", "Nu găsesc acest oraș",
            "Alege un oraș ca să vezi prognoza", "Alege un oraș", "Ștergi %s?", "Șterge",
            "Notificare", "Notificare la %s", "Notificare dezactivată", "Permite notificările",
            "Niciun loc selectat", "Schimbă ora", "Schimbări bruște în timpul zilei: %s", "Încearcă acum",
            "Dezactivează tot", "Alege locurile", "Permite activitatea în fundal", "Notificări pentru", "Gata",
            "Deschide aplicația ca să îți găsesc locația", "Alege-le din meniul de notificări",
            "Nu am putut verifica prognoza pentru toate locurile", "%s: schimbare de vreme", "Limbă",
            "Temă", "Cer", "Apus", "Natură", "Miezul nopții",
            "Pictograme", "Culori", "Personaje", "Colorate", "Linii",
            "Senin", "Parțial noros", "Noros", "Ceață", "Burniță", "Ploaie",
            "Ploaie puternică", "Ploaie înghețată", "Ninsoare", "Ninsoare puternică", "Furtună", "Furtună cu grindină",
            "Viscol", "Umbrela nu ajută, îmbracă-te gros",
            "UmmBrella %s este disponibilă", "Descarcă noua versiune, apoi deschide fișierul ca s-o instalezi.", "Descarcă", "Mai târziu"
        },
        { // zh
            "要", "可能", "不用", "带上雨伞", "会下雪，带上雨伞",
            "带一把以防万一", "今天不需要带伞",
            "降水概率：%d%%", "降水量：%s 毫米",
            "气温：%s °C", "%d 至 %d", "风很大，穿雨衣更好",
            "正在查看天气预报", "你在哪里？", "找不到你的位置。请点上方的 + 添加城市",
            "不知道", "请检查网络后重试",
            "天气预报服务暂时不可用，请稍后再试", "来源：%s",
            "你的位置", "我的位置", "刷新",
            "添加地点", "例如：北京", "在列表中长按地点即可删除。", "搜索", "取消",
            "正在搜索：%s", "未找到", "找不到这个城市",
            "选择城市以查看天气预报", "选择城市", "删除 %s？", "删除",
            "通知", "%s 通知", "通知已关闭", "允许通知",
            "未选择地点", "更改时间", "白天天气突变提醒：%s", "立即试用",
            "全部关闭", "选择地点", "允许后台运行", "接收以下地点的通知", "完成",
            "打开应用以确定你的位置", "请在通知菜单中选择",
            "未能查看所有地点的天气预报", "%s：天气有变", "语言",
            "主题", "天空", "日落", "自然", "午夜",
            "图标", "颜色", "卡通", "彩色", "线条",
            "晴", "多云", "阴", "雾", "毛毛雨", "雨",
            "大雨", "冻雨", "雪", "大雪", "雷暴", "雷暴伴冰雹",
            "暴风雪", "雨伞没用，注意保暖",
            "UmmBrella %s 已发布", "下载新版本，然后打开文件进行安装。", "下载", "稍后"
        },
        { // zh-TW
            "要", "也許", "不用", "帶把傘", "會下雪，帶把傘",
            "帶一把以防萬一", "今天不需要帶傘",
            "降雨機率：%d%%", "降雨量：%s 毫米",
            "氣溫：%s °C", "%d 至 %d", "風很大，穿雨衣比較好",
            "正在查看天氣預報", "你在哪裡？", "找不到你的位置。請點上方的 + 新增城市",
            "不知道", "請檢查網路後再試一次",
            "天氣預報服務暫時無法使用，請稍後再試", "來源：%s",
            "你的位置", "我的位置", "重新整理",
            "新增地點", "例如：台北", "在清單中長按地點即可移除。", "搜尋", "取消",
            "正在搜尋：%s", "找不到", "找不到這個城市",
            "選擇城市以查看天氣預報", "選擇城市", "要移除 %s 嗎？", "移除",
            "通知", "%s 通知", "通知已關閉", "允許通知",
            "未選擇地點", "變更時間", "白天天氣突變提醒：%s", "立即試用",
            "全部關閉", "選擇地點", "允許在背景執行", "接收以下地點的通知", "完成",
            "開啟應用程式以找到你的位置", "請在通知選單中選擇",
            "無法查看所有地點的天氣預報", "%s：天氣有變", "語言",
            "主題", "天空", "日落", "自然", "午夜",
            "圖示", "顏色", "卡通", "彩色", "線條",
            "晴", "多雲", "陰", "霧", "毛毛雨", "雨",
            "大雨", "凍雨", "雪", "大雪", "雷雨", "雷雨夾冰雹",
            "暴風雪", "雨傘沒有用，注意保暖",
            "UmmBrella %s 已推出", "下載新版本，然後開啟檔案進行安裝。", "下載", "稍後"
        },
        { // hi
            "हाँ", "शायद", "नहीं", "छाता ले जाएँ", "बर्फ़ गिरेगी, छाता ले जाएँ",
            "एहतियात के लिए छाता ले जाएँ", "आज छाते की ज़रूरत नहीं है",
            "वर्षा की संभावना: %d%%", "मात्रा: %s मिमी",
            "तापमान: %s °C", "%d से %d", "तेज़ हवा है, रेनकोट बेहतर रहेगा",
            "पूर्वानुमान देखा जा रहा है", "आप कहाँ हैं?", "आपका स्थान नहीं मिला। ऊपर + से शहर जोड़ें",
            "पता नहीं", "इंटरनेट जाँचें और फिर कोशिश करें",
            "पूर्वानुमान सेवा अभी बंद है, बाद में कोशिश करें", "स्रोत: %s",
            "आपका स्थान", "मेरा स्थान", "रीफ़्रेश करें",
            "स्थान जोड़ें", "जैसे: दिल्ली", "स्थान हटाने के लिए उसे सूची में दबाकर रखें।", "खोजें", "रद्द करें",
            "खोज जारी: %s", "नहीं मिला", "यह शहर नहीं मिला",
            "पूर्वानुमान देखने के लिए शहर चुनें", "शहर चुनें", "%s को हटाएँ?", "हटाएँ",
            "सूचना", "सूचना का समय: %s", "सूचना बंद है", "सूचनाओं की अनुमति दें",
            "कोई स्थान नहीं चुना गया", "समय बदलें", "दिन में अचानक बदलाव: %s", "अभी आज़माएँ",
            "सब बंद करें", "स्थान चुनें", "बैकग्राउंड में चलने की अनुमति दें", "इन स्थानों की सूचना", "हो गया",
            "स्थान पता करने के लिए ऐप खोलें", "इन्हें सूचना मेनू में चुनें",
            "सभी स्थानों का पूर्वानुमान नहीं देखा जा सका", "%s: मौसम में बदलाव", "भाषा",
            "थीम", "आसमान", "सूर्यास्त", "प्रकृति", "आधी रात",
            "आइकन", "रंग", "किरदार", "रंगीन", "रेखाएँ",
            "साफ़ आसमान", "आंशिक बादल", "बादल", "कोहरा", "बूंदाबांदी", "बारिश",
            "तेज़ बारिश", "जमने वाली बारिश", "बर्फ़बारी", "भारी बर्फ़बारी", "गरज के साथ तूफ़ान", "ओलों के साथ तूफ़ान",
            "बर्फ़ीला तूफ़ान", "छाता काम नहीं आएगा, गर्म कपड़े पहनें",
            "UmmBrella %s उपलब्ध है", "नया संस्करण डाउनलोड करें, फिर इंस्टॉल करने के लिए फ़ाइल खोलें।", "डाउनलोड करें", "बाद में"
        },
        { // es
            "SÍ", "QUIZÁS", "NO", "Lleva paraguas", "Va a nevar, lleva paraguas",
            "Llévalo por si acaso", "Hoy no necesitas paraguas",
            "Probabilidad de precipitación: %d %%", "Cantidad: %s mm",
            "Temperatura: %s °C", "%d a %d", "Viento fuerte, mejor un impermeable",
            "Consultando el pronóstico", "¿Dónde estás?", "No encuentro tu ubicación. Añade una ciudad con + arriba",
            "No lo sé", "Revisa tu conexión a internet e inténtalo de nuevo",
            "El servicio de pronóstico no funciona ahora, inténtalo más tarde", "Fuente: %s",
            "Tu ubicación", "Mi ubicación", "Actualizar",
            "Añadir un lugar", "p. ej. Madrid", "Para quitar un lugar, mantenlo pulsado en la lista.", "Buscar", "Cancelar",
            "Buscando: %s", "No aparece", "No encuentro esa ciudad",
            "Elige una ciudad para ver el pronóstico", "Elige una ciudad", "¿Quitar %s?", "Quitar",
            "Notificación", "Notificación a las %s", "Notificación desactivada", "Permitir notificaciones",
            "Ningún lugar elegido", "Cambiar la hora", "Cambios bruscos durante el día: %s", "Probar ahora",
            "Desactivar todo", "Elegir lugares", "Permitir actividad en segundo plano", "Notificaciones para", "Listo",
            "Abre la aplicación para encontrar tu ubicación", "Elígelos en el menú de notificaciones",
            "No pude consultar el pronóstico de todos los lugares", "%s: cambio de tiempo", "Idioma",
            "Tema", "Cielo", "Atardecer", "Naturaleza", "Medianoche",
            "Iconos", "Colores", "Personajes", "A color", "Líneas",
            "Despejado", "Parcialmente nublado", "Nublado", "Niebla", "Llovizna", "Lluvia",
            "Lluvia fuerte", "Lluvia helada", "Nieve", "Nevada fuerte", "Tormenta", "Tormenta con granizo",
            "Ventisca", "El paraguas no servirá, abrígate bien",
            "UmmBrella %s ya está disponible", "Descarga la nueva versión y abre el archivo para instalarla.", "Descargar", "Más tarde"
        },
        { // ar
            "نعم", "ربما", "لا", "خذ مظلة", "ستتساقط الثلوج، خذ مظلة",
            "خذها احتياطًا", "لا تحتاج إلى مظلة اليوم",
            "احتمال هطول الأمطار: %d%%", "الكمية: %s مم",
            "درجة الحرارة: %s °C", "%d إلى %d", "رياح قوية، معطف المطر أفضل",
            "جارٍ التحقق من التوقعات", "أين أنت؟", "لا أستطيع تحديد موقعك. أضف مدينة بالضغط على + في الأعلى",
            "لا أعرف", "تحقق من الإنترنت وحاول مرة أخرى",
            "خدمة التوقعات لا تعمل حاليًا، حاول لاحقًا", "المصدر: %s",
            "موقعك", "موقعي", "تحديث",
            "إضافة مكان", "مثلًا: القاهرة", "لإزالة مكان، اضغط عليه مطولًا في القائمة.", "بحث", "إلغاء",
            "جارٍ البحث: %s", "غير موجود", "لا أستطيع العثور على هذه المدينة",
            "اختر مدينة لعرض التوقعات", "اختر مدينة", "إزالة %s؟", "إزالة",
            "الإشعار", "إشعار الساعة %s", "الإشعار متوقف", "السماح بالإشعارات",
            "لم يتم اختيار أي مكان", "تغيير الوقت", "التغيرات المفاجئة خلال اليوم: %s", "جرّب الآن",
            "إيقاف الكل", "اختيار الأماكن", "السماح بالعمل في الخلفية", "إشعارات لـ", "تم",
            "افتح التطبيق لتحديد موقعك", "اخترها من قائمة الإشعارات",
            "تعذر التحقق من التوقعات لجميع الأماكن", "%s: تغير في الطقس", "اللغة",
            "المظهر", "السماء", "الغروب", "الطبيعة", "منتصف الليل",
            "الأيقونات", "الألوان", "شخصيات", "ملونة", "خطوط",
            "صحو", "غائم جزئيًا", "غائم", "ضباب", "رذاذ", "مطر",
            "مطر غزير", "مطر متجمد", "ثلج", "ثلج كثيف", "عاصفة رعدية", "عاصفة رعدية مع برد",
            "عاصفة ثلجية", "المظلة لن تفيد، ارتدِ ملابس دافئة",
            "يتوفر UmmBrella %s", "نزّل الإصدار الجديد، ثم افتح الملف لتثبيته.", "تنزيل", "لاحقًا"
        },
        { // fr
            "OUI", "PEUT-ÊTRE", "NON", "Prends un parapluie", "Il va neiger, prends un parapluie",
            "Prends-en un au cas où", "Pas besoin de parapluie aujourd'hui",
            "Risque de précipitations : %d %%", "Quantité : %s mm",
            "Température : %s °C", "%d à %d", "Vent fort, mieux vaut un imperméable",
            "Je consulte les prévisions", "Où es-tu ?", "Je ne trouve pas ta position. Ajoute une ville avec + en haut",
            "Je ne sais pas", "Vérifie ta connexion internet et réessaie",
            "Le service météo ne répond pas, réessaie plus tard", "Source : %s",
            "Ta position", "Ma position", "Actualiser",
            "Ajouter un lieu", "p. ex. Paris", "Pour supprimer un lieu, appuie longuement dessus dans la liste.", "Chercher", "Annuler",
            "Recherche : %s", "Introuvable", "Je ne trouve pas cette ville",
            "Choisis une ville pour voir les prévisions", "Choisis une ville", "Supprimer %s ?", "Supprimer",
            "Notification", "Notification à %s", "Notification désactivée", "Autoriser les notifications",
            "Aucun lieu choisi", "Changer l'heure", "Changements soudains en journée : %s", "Essayer maintenant",
            "Tout désactiver", "Choisir les lieux", "Autoriser l'activité en arrière-plan", "Notifications pour", "Terminé",
            "Ouvre l'application pour trouver ta position", "Choisis-les dans le menu des notifications",
            "Je n'ai pas pu vérifier les prévisions de tous les lieux", "%s : changement de temps", "Langue",
            "Thème", "Ciel", "Coucher de soleil", "Nature", "Minuit",
            "Icônes", "Couleurs", "Personnages", "En couleur", "Lignes",
            "Dégagé", "Partiellement nuageux", "Nuageux", "Brouillard", "Bruine", "Pluie",
            "Forte pluie", "Pluie verglaçante", "Neige", "Fortes chutes de neige", "Orage", "Orage avec grêle",
            "Blizzard", "Un parapluie ne servira à rien, couvre-toi bien",
            "UmmBrella %s est disponible", "Télécharge la nouvelle version, puis ouvre le fichier pour l'installer.", "Télécharger", "Plus tard"
        },
        { // pt
            "SIM", "TALVEZ", "NÃO", "Leve um guarda-chuva", "Vai nevar, leve um guarda-chuva",
            "Leve um por precaução", "Hoje você não precisa de guarda-chuva",
            "Probabilidade de precipitação: %d%%", "Quantidade: %s mm",
            "Temperatura: %s °C", "%d a %d", "Vento forte, melhor uma capa de chuva",
            "Consultando a previsão", "Onde você está?", "Não encontro sua localização. Adicione uma cidade no + acima",
            "Não sei", "Verifique a internet e tente de novo",
            "O serviço de previsão está fora do ar, tente mais tarde", "Fonte: %s",
            "Sua localização", "Minha localização", "Atualizar",
            "Adicionar um lugar", "ex.: São Paulo", "Para remover um lugar, mantenha-o pressionado na lista.", "Buscar", "Cancelar",
            "Buscando: %s", "Não achei", "Não encontro essa cidade",
            "Escolha uma cidade para ver a previsão", "Escolha uma cidade", "Remover %s?", "Remover",
            "Notificação", "Notificação às %s", "Notificação desativada", "Permitir notificações",
            "Nenhum lugar escolhido", "Mudar o horário", "Mudanças bruscas durante o dia: %s", "Testar agora",
            "Desativar tudo", "Escolher lugares", "Permitir atividade em segundo plano", "Notificações para", "Pronto",
            "Abra o aplicativo para encontrar sua localização", "Escolha no menu de notificações",
            "Não consegui consultar a previsão de todos os lugares", "%s: mudança no tempo", "Idioma",
            "Tema", "Céu", "Pôr do sol", "Natureza", "Meia-noite",
            "Ícones", "Cores", "Personagens", "Coloridos", "Linhas",
            "Céu limpo", "Parcialmente nublado", "Nublado", "Nevoeiro", "Garoa", "Chuva",
            "Chuva forte", "Chuva congelante", "Neve", "Neve forte", "Trovoada", "Trovoada com granizo",
            "Nevasca", "O guarda-chuva não vai ajudar, agasalhe-se bem",
            "UmmBrella %s está disponível", "Baixe a nova versão e abra o arquivo para instalar.", "Baixar", "Mais tarde"
        },
        { // ru
            "ДА", "ВОЗМОЖНО", "НЕТ", "Возьми зонт", "Будет снег, возьми зонт",
            "Возьми на всякий случай", "Сегодня зонт не нужен",
            "Вероятность осадков: %d %%", "Количество: %s мм",
            "Температура: %s °C", "от %d до %d", "Сильный ветер, лучше дождевик",
            "Проверяю прогноз", "Где ты?", "Не могу определить местоположение. Добавь город через + вверху",
            "Не знаю", "Проверь интернет и попробуй снова",
            "Сервис прогноза сейчас не работает, попробуй позже", "Источник: %s",
            "Твоё местоположение", "Моё местоположение", "Обновить",
            "Добавить место", "напр. Москва", "Чтобы удалить место, удерживай его в списке.", "Найти", "Отмена",
            "Ищу: %s", "Не найдено", "Не могу найти этот город",
            "Выбери город, чтобы увидеть прогноз", "Выбери город", "Удалить %s?", "Удалить",
            "Уведомление", "Уведомление в %s", "Уведомление выключено", "Разрешить уведомления",
            "Места не выбраны", "Изменить время", "Резкие изменения в течение дня: %s", "Проверить сейчас",
            "Выключить все", "Выбрать места", "Разрешить работу в фоне", "Уведомления для", "Готово",
            "Открой приложение, чтобы определить место", "Выбери их в меню уведомлений",
            "Не удалось проверить прогноз для всех мест", "%s: погода меняется", "Язык",
            "Тема", "Небо", "Закат", "Природа", "Полночь",
            "Значки", "Цвета", "Персонажи", "Цветные", "Линии",
            "Ясно", "Переменная облачность", "Облачно", "Туман", "Морось", "Дождь",
            "Сильный дождь", "Ледяной дождь", "Снег", "Сильный снег", "Гроза", "Гроза с градом",
            "Метель", "Зонт не поможет, оденься теплее",
            "Доступна UmmBrella %s", "Скачай новую версию и открой файл, чтобы установить её.", "Скачать", "Позже"
        },
        { // de
            "JA", "VIELLEICHT", "NEIN", "Nimm einen Regenschirm mit", "Es schneit, nimm einen Schirm mit",
            "Nimm sicherheitshalber einen mit", "Heute brauchst du keinen Regenschirm",
            "Niederschlagsrisiko: %d %%", "Menge: %s mm",
            "Temperatur: %s °C", "%d bis %d", "Starker Wind, besser eine Regenjacke",
            "Ich prüfe die Vorhersage", "Wo bist du?", "Ich finde deinen Standort nicht. Füge oben mit + eine Stadt hinzu",
            "Weiß nicht", "Prüfe dein Internet und versuche es erneut",
            "Der Wetterdienst ist gerade nicht erreichbar, versuche es später", "Quelle: %s",
            "Dein Standort", "Mein Standort", "Aktualisieren",
            "Ort hinzufügen", "z. B. Berlin", "Zum Entfernen den Ort in der Liste gedrückt halten.", "Suchen", "Abbrechen",
            "Suche: %s", "Nicht gefunden", "Ich finde diese Stadt nicht",
            "Wähle eine Stadt für die Vorhersage", "Stadt wählen", "%s entfernen?", "Entfernen",
            "Benachrichtigung", "Benachrichtigung um %s", "Benachrichtigung aus", "Benachrichtigungen erlauben",
            "Keine Orte ausgewählt", "Uhrzeit ändern", "Plötzliche Änderungen am Tag: %s", "Jetzt testen",
            "Alles ausschalten", "Orte auswählen", "Hintergrundaktivität erlauben", "Benachrichtigungen für", "Fertig",
            "Öffne die App, damit ich deinen Standort finde", "Wähle sie im Benachrichtigungsmenü",
            "Ich konnte die Vorhersage nicht für alle Orte prüfen", "%s: Wetteränderung", "Sprache",
            "Design", "Himmel", "Sonnenuntergang", "Natur", "Mitternacht",
            "Symbole", "Farben", "Figuren", "Bunt", "Linien",
            "Klar", "Teilweise bewölkt", "Bewölkt", "Nebel", "Nieselregen", "Regen",
            "Starker Regen", "Gefrierender Regen", "Schnee", "Starker Schneefall", "Gewitter", "Gewitter mit Hagel",
            "Schneesturm", "Ein Schirm hilft nicht, zieh dich warm an",
            "UmmBrella %s ist verfügbar", "Lade die neue Version herunter und öffne die Datei, um sie zu installieren.", "Herunterladen", "Später"
        },
        { // it
            "SÌ", "FORSE", "NO", "Prendi l'ombrello", "Nevicherà, prendi l'ombrello",
            "Prendilo per sicurezza", "Oggi non ti serve l'ombrello",
            "Probabilità di precipitazioni: %d%%", "Quantità: %s mm",
            "Temperatura: %s °C", "da %d a %d", "Vento forte, meglio un impermeabile",
            "Controllo le previsioni", "Dove sei?", "Non trovo la tua posizione. Aggiungi una città con + in alto",
            "Non lo so", "Controlla la connessione a internet e riprova",
            "Il servizio meteo non funziona al momento, riprova più tardi", "Fonte: %s",
            "La tua posizione", "La mia posizione", "Aggiorna",
            "Aggiungi un luogo", "es. Roma", "Per rimuovere un luogo, tienilo premuto nell'elenco.", "Cerca", "Annulla",
            "Cerco: %s", "Non trovata", "Non trovo questa città",
            "Scegli una città per vedere le previsioni", "Scegli una città", "Rimuovere %s?", "Rimuovi",
            "Notifica", "Notifica alle %s", "Notifica disattivata", "Consenti le notifiche",
            "Nessun luogo scelto", "Cambia orario", "Cambiamenti improvvisi durante il giorno: %s", "Prova ora",
            "Disattiva tutto", "Scegli i luoghi", "Consenti l'attività in background", "Notifiche per", "Fatto",
            "Apri l'app per trovare la tua posizione", "Sceglili nel menu delle notifiche",
            "Non sono riuscito a controllare le previsioni per tutti i luoghi", "%s: il tempo cambia", "Lingua",
            "Tema", "Cielo", "Tramonto", "Natura", "Mezzanotte",
            "Icone", "Colori", "Personaggi", "A colori", "Linee",
            "Sereno", "Parzialmente nuvoloso", "Nuvoloso", "Nebbia", "Pioviggine", "Pioggia",
            "Pioggia forte", "Pioggia gelata", "Neve", "Neve forte", "Temporale", "Temporale con grandine",
            "Bufera di neve", "L'ombrello non serve, copriti bene",
            "UmmBrella %s è disponibile", "Scarica la nuova versione, poi apri il file per installarla.", "Scarica", "Più tardi"
        },
        { // kk
            "ИӘ", "МҮМКІН", "ЖОҚ", "Қолшатыр ал", "Қар жауады, қолшатыр ал",
            "Қолшатырды қалай болғанда да ала шық", "Бүгін қолшатыр керек емес",
            "Жауын-шашын ықтималдығы: %d%%", "Мөлшері: %s мм",
            "Температура: %s °C", "%d … %d", "Жел қатты, жаңбырдан қорғайтын плащ дұрыс",
            "Ауа райы болжамын тексеріп жатырмын", "Сен қайдасың?", "Орналасқан жеріңді таба алмадым. Жоғарыдағы + арқылы қала қос",
            "Білмеймін", "Интернетті тексеріп, қайталап көр",
            "Болжам қызметі қазір жұмыс істемейді, кейінірек қайталап көр", "Дереккөз: %s",
            "Сенің орналасқан жерің", "Менің орным", "Жаңарту",
            "Орын қосу", "мысалы, Алматы", "Орынды жою үшін оны тізімде басып тұр.", "Іздеу", "Бас тарту",
            "Іздеп жатырмын: %s", "Табылмады", "Бұл қаланы таба алмадым",
            "Болжамды көру үшін қала таңда", "Қала таңда", "%s жойылсын ба?", "Жою",
            "Хабарландыру", "Хабарландыру: %s", "Хабарландыру өшірулі", "Хабарландыруларға рұқсат беру",
            "Орын таңдалмаған", "Уақытты өзгерту", "Күн ішіндегі күрт өзгерістер: %s", "Қазір тексеріп көру",
            "Барлығын өшіру", "Орындарды таңдау", "Фондық режимде жұмыс істеуге рұқсат беру", "Хабарландыру алатын орындар", "Дайын",
            "Орныңды анықтау үшін қолданбаны аш", "Оларды хабарландыру мәзірінен таңда",
            "Барлық орынның болжамын тексере алмадым", "%s: ауа райы өзгереді", "Тіл",
            "Тақырып", "Аспан", "Күн батуы", "Табиғат", "Түн ортасы",
            "Белгішелер", "Түстер", "Кейіпкерлер", "Түрлі түсті", "Сызықтар",
            "Ашық", "Ішінара бұлтты", "Бұлтты", "Тұман", "Сіркіреме жаңбыр", "Жаңбыр",
            "Қатты жаңбыр", "Мұздақ жаңбыр", "Қар", "Қалың қар", "Найзағай", "Бұршақты найзағай",
            "Боран", "Қолшатыр көмектеспейді, жылы киін",
            "UmmBrella %s шықты", "Жаңа нұсқаны жүктеп ал, содан кейін орнату үшін файлды аш.", "Жүктеу", "Кейін"
        }
    };

    static int index(String lang) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i].equals(lang)) return i;
        return 0;
    }

    static String get(String lang, K key, Object... args) {
        if (lang.equals("ar")) { // da se vremena i imena ne ispremecu u tekstu zdesna nalijevo
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof String) args[i] = "\u2068" + args[i] + "\u2069";
            }
        }
        // Uvijek kroz format, jer "%%" mora postati "%".
        return String.format(Locale.ROOT, ALL[index(lang)][key.ordinal()], args);
    }

    /** Vremenska pojava i sati, npr. "Snow · 14:00–16:00". */
    static String during(String lang, K state, int from, int to) {
        String hours = String.format(Locale.ROOT, "%02d:00–%02d:00", from, to);
        return get(lang, state) + " · " + (lang.equals("ar") ? "\u2068" + hours + "\u2069" : hours);
    }

    /** Decimalni zarez ili tacka. */
    static String decimal(String lang, double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        return lang.equals("en") || lang.startsWith("zh") || lang.equals("hi") || lang.equals("ar")
                ? s : s.replace('.', ',');
    }
}
